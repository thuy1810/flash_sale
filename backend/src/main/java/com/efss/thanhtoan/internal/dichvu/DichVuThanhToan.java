package com.efss.thanhtoan.internal.dichvu;

import com.efss.donhang.CongGiaoTiepDonHang;
import com.efss.donhang.DuLieuDonHang;
import com.efss.donhang.DuLieuDongDonHang;
import com.efss.dungchung.DichVuNhatKyKiemToan;
import com.efss.dungchung.DichVuOutbox;
import com.efss.dungchung.NgoaiLeEfss;
import com.efss.thanhtoan.CongGiaoTiepThanhToan;
import com.efss.thanhtoan.DuLieuGiaoDichThanhToan;
import com.efss.thanhtoan.internal.dulieu.YeuCauThanhToan.*;
import com.efss.thanhtoan.internal.kholuutru.KhoLuuTruGiaoDichThanhToan;
import com.efss.thanhtoan.internal.mohinh.ThucTheGiaoDichThanhToan;
import com.efss.thanhtoan.internal.tichhop.CongKetNoiThanhToan;
import com.efss.tonkho.CongGiaoTiepTonKho;
import com.efss.tonkho.DuLieuTonKho;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Dịch vụ xử lý thanh toán đơn hàng, xác thực Webhook chữ ký HMAC-SHA256, chống trùng lặp idempotent và theo dõi ngắt mạch.
 */
@Service
public class DichVuThanhToan implements CongGiaoTiepThanhToan {
    private final KhoLuuTruGiaoDichThanhToan khoGiaoDich;
    private final CongGiaoTiepDonHang congDonHang;
    private final CongGiaoTiepTonKho congTonKho;
    private final CongKetNoiThanhToan congKetNoiThanhToan;
    private final DichVuNhatKyKiemToan dichVuNhatKyKiemToan;
    private final DichVuOutbox dichVuOutbox;
    private final CircuitBreakerRegistry soDangKyNgatMach;
    private final String biMatWebhook;

    public DichVuThanhToan(
            KhoLuuTruGiaoDichThanhToan khoGiaoDich,
            CongGiaoTiepDonHang congDonHang,
            CongGiaoTiepTonKho congTonKho,
            CongKetNoiThanhToan congKetNoiThanhToan,
            DichVuNhatKyKiemToan dichVuNhatKyKiemToan,
            DichVuOutbox dichVuOutbox,
            CircuitBreakerRegistry soDangKyNgatMach,
            @Value("${efss.payment.webhook-secret}") String biMatWebhook
    ) {
        this.khoGiaoDich = khoGiaoDich;
        this.congDonHang = congDonHang;
        this.congTonKho = congTonKho;
        this.congKetNoiThanhToan = congKetNoiThanhToan;
        this.dichVuNhatKyKiemToan = dichVuNhatKyKiemToan;
        this.dichVuOutbox = dichVuOutbox;
        this.soDangKyNgatMach = soDangKyNgatMach;
        this.biMatWebhook = biMatWebhook;
    }

    /**
     * Khởi tạo thanh toán qua bộ chuyển đổi cổng thanh toán + Resilience4j Circuit Breaker (QAS-04, NFR-12, BR-06, BR-07).
     */
    public Map<String, Object> thanhToanDonHang(Long maNguoiDung, Long maDonHang, YeuCauThanhToanDonHang yeuCau) {
        String nhaCungCap = (yeuCau != null && yeuCau.nhaCungCap() != null && !yeuCau.nhaCungCap().isBlank())
                ? yeuCau.nhaCungCap().trim().toUpperCase() : "MOCK_PAY";
        String maThamChieuCong = (yeuCau != null && yeuCau.khoaChongTrungThanhToan() != null && !yeuCau.khoaChongTrungThanhToan().isBlank())
                ? yeuCau.khoaChongTrungThanhToan().trim() : "TXN-" + UUID.randomUUID();
        String cheDoGiaLap = (yeuCau != null && yeuCau.cheDoGiaLap() != null)
                ? yeuCau.cheDoGiaLap().trim().toUpperCase() : "SUCCESS";

        // 1. Kiểm tra tính lũy đẳng (idempotency) TRƯỚC khi gọi cổng thanh toán bên thứ ba (BR-06, NFR-19)
        Optional<ThucTheGiaoDichThanhToan> giaoDichCu = khoGiaoDich.findByNhaCungCapAndMaThamChieuCong(nhaCungCap, maThamChieuCong);
        if (giaoDichCu.isPresent()) {
            DuLieuDonHang donHangCu = congDonHang.timTheoMa(giaoDichCu.get().layMaDonHang())
                    .orElseThrow(() -> NgoaiLeEfss.khongTimThay("Không tìm thấy đơn hàng"));
            if (!donHangCu.maNguoiDung().equals(maNguoiDung)) {
                throw NgoaiLeEfss.khongCoQuyen("Bạn không sở hữu đơn hàng này");
            }
            return taoPhanHoiThanhToan(donHangCu, giaoDichCu.get(), true, "Yêu cầu thanh toán trùng lặp — trả kết quả đã xử lý (Idempotent)");
        }

        // 2. Kiểm tra trước quyền sở hữu và trạng thái đơn hàng (đọc không khóa trước khi gọi mạng ngoài)
        DuLieuDonHang donKiemTra = congDonHang.timTheoMa(maDonHang)
                .orElseThrow(() -> NgoaiLeEfss.khongTimThay("Không tìm thấy đơn hàng #" + maDonHang));
        if (!donKiemTra.maNguoiDung().equals(maNguoiDung)) {
            throw NgoaiLeEfss.khongCoQuyen("Bạn không có quyền thanh toán đơn hàng này");
        }
        if ("PAID".equals(donKiemTra.trangThai())) {
            return Map.of("id", donKiemTra.maDonHang(), "status", "PAID", "order", donKiemTra, "idempotentReplay", true);
        }
        if (!"PENDING_PAYMENT".equals(donKiemTra.trangThai())) {
            throw NgoaiLeEfss.yeuCauKhongHopLe("Đơn hàng đang ở trạng thái " + donKiemTra.trangThai() + ", không thể thanh toán.");
        }
        if (donKiemTra.hanThanhToan().isBefore(Instant.now())) {
            throw NgoaiLeEfss.yeuCauKhongHopLe("Đơn hàng đã quá thời hạn giữ hàng 10 phút, không thể thanh toán.");
        }

        // 3. Gọi cổng thanh toán ngoài qua Adapter + Resilience4j Circuit Breaker (BÊN NGOÀI khóa giao dịch DB!)
        CongKetNoiThanhToan.KetQuaThuTienCong ketQuaCong =
                congKetNoiThanhToan.thuTien(maDonHang, donKiemTra.tongThanhToan(), maThamChieuCong, cheDoGiaLap);

        if (!ketQuaCong.daKetNoiCong()) {
            // QAS-04 & BR-07: Cổng lỗi/quá thời gian -> GIỮ NGUYÊN đơn ở trạng thái PENDING_PAYMENT trong hạn 10 phút!
            ghiNhanLoiHetThoiGian(maDonHang, nhaCungCap, maThamChieuCong + "-ERR-" + System.currentTimeMillis(),
                    donKiemTra.tongThanhToan(), ketQuaCong.thongDiep());
            throw NgoaiLeEfss.dichVuTamNgung(
                    ketQuaCong.ngatMachDangMo() ? "PAYMENT_CIRCUIT_OPEN" : "PAYMENT_GATEWAY_UNAVAILABLE",
                    ketQuaCong.thongDiep()
            );
        }

        // 4. Xử lý callback có chữ ký (nếu là DUPLICATE_WEBHOOK, gửi lặp 2 lần để chứng minh BR-06 idempotency!)
        String trangThaiCallback = ketQuaCong.thanhToanDuocDuyet() ? "SUCCEEDED" : "FAILED";
        YeuCauWebhookThanhToan webhook = new YeuCauWebhookThanhToan(
                maDonHang, nhaCungCap, maThamChieuCong, trangThaiCallback, donKiemTra.tongThanhToan()
        );
        String chuKy = kyWebhook(webhook);
        Map<String, Object> ketQuaLanMot = xuLyWebhookCoChuKy(webhook, chuKy);

        if ("DUPLICATE_WEBHOOK".equals(cheDoGiaLap)) {
            // Giả lập cổng thanh toán gửi trùng callback webhook -> bắt buộc bỏ qua an toàn theo cơ chế lũy đẳng!
            Map<String, Object> ketQuaLapLai = xuLyWebhookCoChuKy(webhook, chuKy);
            Map<String, Object> ketQuaTongHop = new LinkedHashMap<>(ketQuaLanMot);
            ketQuaTongHop.put("duplicateWebhookTested", true);
            ketQuaTongHop.put("duplicateReplayHandledSafely", Boolean.TRUE.equals(ketQuaLapLai.get("idempotentReplay")));
            return ketQuaTongHop;
        }

        return ketQuaLanMot;
    }

    /**
     * Điểm tiếp nhận Webhook thanh toán kèm xác minh chữ ký HMAC-SHA256 và bảo vệ phát lại lũy đẳng (BR-06, NFR-09, R-03).
     */
    @Transactional
    public Map<String, Object> xuLyWebhookCoChuKy(YeuCauWebhookThanhToan yeuCau, String chuKyCungCap) {
        String chuKyKyVong = kyWebhook(yeuCau);
        if (chuKyCungCap == null || !chuKyKyVong.equals(chuKyCungCap)) {
            throw NgoaiLeEfss.khongCoQuyen("Chữ ký Webhook thanh toán (HMAC-SHA256) không hợp lệ — từ chối giả mạo!");
        }

        // 1. Chống xử lý trùng lặp theo khóa duy nhất (nhaCungCap, maThamChieuCong)
        Optional<ThucTheGiaoDichThanhToan> daTonTai = khoGiaoDich.findByNhaCungCapAndMaThamChieuCong(
                yeuCau.nhaCungCap(), yeuCau.maThamChieuCong()
        );
        if (daTonTai.isPresent()) {
            DuLieuDonHang donHang = congDonHang.timTheoMa(daTonTai.get().layMaDonHang()).orElseThrow();
            return taoPhanHoiThanhToan(donHang, daTonTai.get(), true, "Webhook trùng lặp đã được bỏ qua an toàn (BR-06)");
        }

        // 2. Khóa bản ghi đơn hàng (FOR UPDATE) để tránh xung đột với tác vụ nền hết hạn (R-03)
        DuLieuDonHang donHang = congDonHang.timTheoMaDeCapNhat(yeuCau.maDonHang())
                .orElseThrow(() -> NgoaiLeEfss.khongTimThay("Không tìm thấy đơn hàng #" + yeuCau.maDonHang()));

        if (donHang.tongThanhToan().compareTo(yeuCau.soTien()) != 0) {
            throw NgoaiLeEfss.yeuCauKhongHopLe("Số tiền thanh toán không khớp với tổng tiền đơn hàng đã chốt (BR-02)");
        }

        ThucTheGiaoDichThanhToan giaoDich = new ThucTheGiaoDichThanhToan();
        giaoDich.datMaDonHang(donHang.maDonHang());
        giaoDich.datNhaCungCap(yeuCau.nhaCungCap());
        giaoDich.datMaThamChieuCong(yeuCau.maThamChieuCong());
        giaoDich.datSoTien(yeuCau.soTien());
        giaoDich.datDuLieuWebhookTho("{\"orderId\":" + yeuCau.maDonHang() + ",\"status\":\"" + yeuCau.trangThai() + "\",\"amount\":" + yeuCau.soTien() + "}");
        giaoDich.datThoiDiemTao(Instant.now());
        giaoDich.datThoiDiemCapNhat(Instant.now());

        // 3. Xử lý thanh toán đến muộn SAU KHI đơn đã hết hạn/hủy (Bảng 4.10 mục #3)
        if (!"PENDING_PAYMENT".equals(donHang.trangThai())) {
            if ("PAID".equals(donHang.trangThai())) {
                giaoDich.datTrangThai("SUCCEEDED");
                khoGiaoDich.save(giaoDich);
                return taoPhanHoiThanhToan(donHang, giaoDich, true, "Đơn hàng đã được thanh toán trước đó");
            }
            giaoDich.datTrangThai("LATE_RECONCILE");
            khoGiaoDich.save(giaoDich);
            dichVuNhatKyKiemToan.ghiNhatKy(donHang.maNguoiDung(), null, "PAYMENT_LATE_RECONCILE", "Order", String.valueOf(donHang.maDonHang()),
                    Map.of("orderStatus", donHang.trangThai()), Map.of("providerTxnRef", yeuCau.maThamChieuCong(), "amount", yeuCau.soTien()),
                    "Thanh toán đến sau khi đơn đã " + donHang.trangThai() + " — ghi nhận chờ đối soát hoàn tiền");
            return taoPhanHoiThanhToan(donHang, giaoDich, false,
                    "Đơn hàng đã hết hạn/hủy trước khi thanh toán tới; giao dịch đã được ghi nhận đối soát.");
        }

        Map<Long, Long> sanPhamTheoMaMuc = donHang.danhSachMatHang().stream()
                .collect(Collectors.toMap(DuLieuDongDonHang::maMucChienDich, DuLieuDongDonHang::maSanPham, (a, b) -> a));

        if ("SUCCEEDED".equalsIgnoreCase(yeuCau.trangThai())) {
            // Xác nhận đơn hàng & chuyển tồn kho Đang giữ -> Đã bán trong CÙNG MỘT giao dịch ACID
            DuLieuDonHang donDaThanhToan = congDonHang.danhDauDaThanhToan(donHang.maDonHang());
            List<DuLieuTonKho> danhSachTonKhoCapNhat = congTonKho.xacNhanGiuHangChoDon(donHang.maDonHang());
            giaoDich.datTrangThai("SUCCEEDED");
            ThucTheGiaoDichThanhToan giaoDichDaLuu = khoGiaoDich.save(giaoDich);

            for (DuLieuTonKho tonKho : danhSachTonKhoCapNhat) {
                Long maSanPham = sanPhamTheoMaMuc.get(tonKho.maMucChienDich());
                if (maSanPham != null) {
                    dichVuOutbox.duaVaoHangDoi("Inventory", String.valueOf(tonKho.maTonKho()), "stock_updated", Map.of(
                            "productId", maSanPham,
                            "campaignItemId", tonKho.maMucChienDich(),
                            "availableStock", tonKho.tonKhaDung(),
                            "reservedStock", tonKho.dangGiu(),
                            "soldStock", tonKho.daBan()
                    ));
                }
            }
            dichVuNhatKyKiemToan.ghiNhatKy(donHang.maNguoiDung(), null, "PAY_ORDER", "Order", String.valueOf(donHang.maDonHang()),
                    Map.of("status", "PENDING_PAYMENT"), Map.of("status", "PAID", "providerTxnRef", yeuCau.maThamChieuCong()),
                    "Thanh toán thành công qua " + yeuCau.nhaCungCap() + ", chuyển tồn kho Đang giữ -> Đã bán");

            dichVuOutbox.duaVaoHangDoi("Order", String.valueOf(donHang.maDonHang()), "order_paid", Map.of(
                    "orderId", donHang.maDonHang(),
                    "orderCode", donDaThanhToan.soDonHang(),
                    "reservationId", donDaThanhToan.maYeuCauMua()
            ));
            return taoPhanHoiThanhToan(donDaThanhToan, giaoDichDaLuu, false, "Thanh toán thành công!");
        } else {
            // Thanh toán THẤT BẠI -> chuyển đơn sang FAILED và hoàn trả ngay Đang giữ -> Khả dụng (BR-08, NFR-21)
            DuLieuDonHang donThatBai = congDonHang.chuyenTrangThaiTuChoThanhToan(donHang.maDonHang(), "FAILED");
            List<DuLieuTonKho> danhSachTonKhoHoanTra = congTonKho.nhaGiuHangChoDon(donHang.maDonHang(), "RELEASED");
            giaoDich.datTrangThai("FAILED");
            ThucTheGiaoDichThanhToan giaoDichDaLuu = khoGiaoDich.save(giaoDich);

            for (DuLieuTonKho tonKho : danhSachTonKhoHoanTra) {
                Long maSanPham = sanPhamTheoMaMuc.get(tonKho.maMucChienDich());
                if (maSanPham != null) {
                    dichVuOutbox.duaVaoHangDoi("Inventory", String.valueOf(tonKho.maTonKho()), "stock_updated", Map.of(
                            "productId", maSanPham,
                            "campaignItemId", tonKho.maMucChienDich(),
                            "availableStock", tonKho.tonKhaDung(),
                            "reservedStock", tonKho.dangGiu(),
                            "soldStock", tonKho.daBan()
                    ));
                }
            }
            dichVuNhatKyKiemToan.ghiNhatKy(donHang.maNguoiDung(), null, "PAY_ORDER_FAILED", "Order", String.valueOf(donHang.maDonHang()),
                    Map.of("status", "PENDING_PAYMENT"), Map.of("status", "FAILED", "providerTxnRef", yeuCau.maThamChieuCong()),
                    "Thanh toán thất bại — đã hoàn trả tồn kho về khả dụng");

            dichVuOutbox.duaVaoHangDoi("Order", String.valueOf(donHang.maDonHang()), "order_cancelled", Map.of(
                    "orderId", donHang.maDonHang(),
                    "reservationId", donThatBai.maYeuCauMua()
            ));
            return taoPhanHoiThanhToan(donThatBai, giaoDichDaLuu, false, "Thanh toán thất bại — tồn kho đã được hoàn trả ngay lập tức.");
        }
    }

    @Transactional
    public void ghiNhanLoiHetThoiGian(Long maDonHang, String nhaCungCap, String maThamChieuCong, BigDecimal soTien, String thongDiep) {
        ThucTheGiaoDichThanhToan giaoDich = new ThucTheGiaoDichThanhToan();
        giaoDich.datMaDonHang(maDonHang);
        giaoDich.datNhaCungCap(nhaCungCap);
        giaoDich.datMaThamChieuCong(maThamChieuCong);
        giaoDich.datSoTien(soTien);
        giaoDich.datTrangThai("TIMEOUT");
        giaoDich.datDuLieuWebhookTho("{\"error\":\"" + thongDiep.replace("\"", "'") + "\"}");
        giaoDich.datThoiDiemTao(Instant.now());
        giaoDich.datThoiDiemCapNhat(Instant.now());
        khoGiaoDich.save(giaoDich);
    }

    /**
     * Ký dữ liệu Webhook bằng thuật toán HMAC-SHA256 mã hóa Base64.
     */
    public String kyWebhook(YeuCauWebhookThanhToan yeuCau) {
        String duLieuKy = yeuCau.maDonHang() + ":" + yeuCau.nhaCungCap() + ":" + yeuCau.maThamChieuCong()
                + ":" + yeuCau.trangThai() + ":" + yeuCau.soTien().stripTrailingZeros().toPlainString();
        try {
            Mac boKyMac = Mac.getInstance("HmacSHA256");
            boKyMac.init(new SecretKeySpec(biMatWebhook.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return Base64.getEncoder().encodeToString(boKyMac.doFinal(duLieuKy.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ngoaiLe) {
            throw new IllegalStateException("Lỗi tạo chữ ký HMAC-SHA256", ngoaiLe);
        }
    }

    public Map<String, Object> cauHinhCongGiaLap(YeuCauCauHinhCongGiaLap yeuCau) {
        boolean batSuCo = yeuCau.batGiaLapSuCoCong() != null ? yeuCau.batGiaLapSuCoCong() : congKetNoiThanhToan.dangGiaLapSuCo();
        int doTre = yeuCau.doTreGiaLapMs() != null ? yeuCau.doTreGiaLapMs() : congKetNoiThanhToan.layDoTreGiaLapMs();
        congKetNoiThanhToan.cauHinhGiaLap(batSuCo, doTre);
        return layTrangThaiNgatMach();
    }

    // ---- Triển khai cổng giao tiếp công khai CongGiaoTiepThanhToan ----

    @Override
    public List<DuLieuGiaoDichThanhToan> timTheoMaDonHang(Long maDonHang) {
        return khoGiaoDich.findByMaDonHangOrderByThoiDiemTaoDesc(maDonHang).stream().map(this::sangDto).toList();
    }

    @Override
    public List<DuLieuGiaoDichThanhToan> layGanDay(int gioiHan) {
        return khoGiaoDich.findByOrderByThoiDiemTaoDesc(PageRequest.of(0, Math.min(gioiHan, 200)))
                .stream().map(this::sangDto).toList();
    }

    @Override
    public Map<String, Object> layTrangThaiNgatMach() {
        var boNgatMach = soDangKyNgatMach.circuitBreaker("paymentGateway");
        return Map.of(
                "state", boNgatMach.getState().name(),
                "failureRate", boNgatMach.getMetrics().getFailureRate(),
                "failedCalls", boNgatMach.getMetrics().getNumberOfFailedCalls(),
                "successfulCalls", boNgatMach.getMetrics().getNumberOfSuccessfulCalls(),
                "forceGatewayOutage", congKetNoiThanhToan.dangGiaLapSuCo(),
                "artificialDelayMs", congKetNoiThanhToan.layDoTreGiaLapMs()
        );
    }

    private Map<String, Object> taoPhanHoiThanhToan(
            DuLieuDonHang donHang, ThucTheGiaoDichThanhToan giaoDich, boolean laPhatLaiIdempotent, String thongDiep) {
        Map<String, Object> phanHoi = new LinkedHashMap<>();
        phanHoi.put("id", donHang.maDonHang());
        phanHoi.put("orderCode", donHang.soDonHang());
        phanHoi.put("reservationId", donHang.maYeuCauMua());
        phanHoi.put("userId", donHang.maNguoiDung());
        phanHoi.put("totalAmount", donHang.tongThanhToan());
        phanHoi.put("status", donHang.trangThai());
        phanHoi.put("paymentId", giaoDich.layMaThamChieuCong());
        phanHoi.put("paidAt", donHang.thanhToanLuc());
        phanHoi.put("createdAt", donHang.thoiDiemTao());
        phanHoi.put("items", donHang.danhSachMatHang());
        phanHoi.put("transaction", sangDto(giaoDich));
        phanHoi.put("idempotentReplay", laPhatLaiIdempotent);
        phanHoi.put("message", thongDiep);
        return phanHoi;
    }

    private DuLieuGiaoDichThanhToan sangDto(ThucTheGiaoDichThanhToan thucThe) {
        return new DuLieuGiaoDichThanhToan(
                thucThe.layMaGiaoDich(),
                thucThe.layMaDonHang(),
                thucThe.layNhaCungCap(),
                thucThe.layMaThamChieuCong(),
                thucThe.laySoTien(),
                thucThe.layTrangThai(),
                thucThe.layThoiDiemTao()
        );
    }
}
