package com.efss.muahang.internal.dichvu;

import com.efss.chiendich.CongGiaoTiepChienDich;
import com.efss.chiendich.ThongTinSanPhamChienDich;
import com.efss.donhang.CongGiaoTiepDonHang;
import com.efss.donhang.DuLieuDonHang;
import com.efss.donhang.DuLieuDongDonHang;
import com.efss.dungchung.CauHinhRabbitMq;
import com.efss.dungchung.DichVuNhatKyKiemToan;
import com.efss.dungchung.DichVuOutbox;
import com.efss.dungchung.NgoaiLeEfss;
import com.efss.dungchung.ThongTinNguoiDungHienTai;
import com.efss.dungchung.VaiTro;
import com.efss.muahang.CongGiaoTiepMuaHang;
import com.efss.muahang.DuLieuYeuCauMua;
import com.efss.muahang.internal.dulieu.YeuCauMuaHang.MatHangDatMua;
import com.efss.muahang.internal.dulieu.YeuCauMuaHang.YeuCauTaoMuaHang;
import com.efss.muahang.internal.dulieu.YeuCauMuaHang.YeuCauThemVaoGioHang;
import com.efss.muahang.internal.kholuutru.KhoLuuTruGioHang;
import com.efss.muahang.internal.kholuutru.KhoLuuTruMucGioHang;
import com.efss.muahang.internal.kholuutru.KhoLuuTruMucYeuCauMua;
import com.efss.muahang.internal.kholuutru.KhoLuuTruYeuCauMua;
import com.efss.muahang.internal.mohinh.ThucTheGioHang;
import com.efss.muahang.internal.mohinh.ThucTheMucGioHang;
import com.efss.muahang.internal.mohinh.ThucTheMucYeuCauMua;
import com.efss.muahang.internal.mohinh.ThucTheYeuCauMua;
import com.efss.sanpham.CongGiaoTiepSanPham;
import com.efss.tonkho.CongGiaoTiepTonKho;
import com.efss.tonkho.DuLieuGiuHang;
import com.efss.tonkho.DuLieuTonKho;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

/**
 * Dịch vụ điều phối quy trình giỏ hàng, giữ chỗ nguyên tử, tạo đơn hàng và hoàn kho (BR-01..BR-08).
 */
@Service
public class DichVuMuaHang implements CongGiaoTiepMuaHang {
    private static final Logger nhatKy = LoggerFactory.getLogger(DichVuMuaHang.class);

    private final KhoLuuTruYeuCauMua khoYeuCauMua;
    private final KhoLuuTruMucYeuCauMua khoMucYeuCauMua;
    private final KhoLuuTruGioHang khoGioHang;
    private final KhoLuuTruMucGioHang khoMucGioHang;
    private final CongGiaoTiepChienDich congChienDich;
    private final CongGiaoTiepTonKho congTonKho;
    private final CongGiaoTiepDonHang congDonHang;
    private final CongGiaoTiepSanPham congSanPham;
    private final DichVuNhatKyKiemToan dichVuNhatKyKiemToan;
    private final DichVuOutbox dichVuOutbox;
    private final RabbitTemplate mauRabbit;
    private final boolean batRabbit;
    private final int thoiHanGiuPhut;
    private final int doSauHangDoiToiDa;
    private final AtomicInteger soYeuCauDangChoHangDoi = new AtomicInteger(0);

    public DichVuMuaHang(
            KhoLuuTruYeuCauMua khoYeuCauMua,
            KhoLuuTruMucYeuCauMua khoMucYeuCauMua,
            KhoLuuTruGioHang khoGioHang,
            KhoLuuTruMucGioHang khoMucGioHang,
            CongGiaoTiepChienDich congChienDich,
            CongGiaoTiepTonKho congTonKho,
            CongGiaoTiepDonHang congDonHang,
            CongGiaoTiepSanPham congSanPham,
            DichVuNhatKyKiemToan dichVuNhatKyKiemToan,
            DichVuOutbox dichVuOutbox,
            ObjectProvider<RabbitTemplate> boCungCapRabbit,
            @Value("${efss.rabbitmq.enabled:false}") boolean batRabbit,
            @Value("${efss.reservation.hold-ttl-minutes:10}") int thoiHanGiuPhut,
            @Value("${efss.rabbitmq.max-queue-depth:2000}") int doSauHangDoiToiDa
    ) {
        this.khoYeuCauMua = khoYeuCauMua;
        this.khoMucYeuCauMua = khoMucYeuCauMua;
        this.khoGioHang = khoGioHang;
        this.khoMucGioHang = khoMucGioHang;
        this.congChienDich = congChienDich;
        this.congTonKho = congTonKho;
        this.congDonHang = congDonHang;
        this.congSanPham = congSanPham;
        this.dichVuNhatKyKiemToan = dichVuNhatKyKiemToan;
        this.dichVuOutbox = dichVuOutbox;
        this.mauRabbit = boCungCapRabbit.getIfAvailable();
        this.batRabbit = batRabbit;
        this.thoiHanGiuPhut = thoiHanGiuPhut;
        this.doSauHangDoiToiDa = doSauHangDoiToiDa;
    }

    /**
     * Luồng đặt mua hợp nhất cho Mua ngay (BUY_NOW), Thanh toán giỏ hàng (CART) và API giữ chỗ (BR-04, BR-06, BR-07).
     */
    public Map<String, Object> guiYeuCauMua(Long maNguoiDung, YeuCauTaoMuaHang yeuCau) {
        String khoaChongTrung = (yeuCau.khoaChongTrung() != null && !yeuCau.khoaChongTrung().isBlank())
                ? yeuCau.khoaChongTrung().trim()
                : UUID.randomUUID().toString();

        // 0. Kiểm tra nhanh khóa chống gửi trùng (idempotency)
        Optional<ThucTheYeuCauMua> banGhiCu = khoYeuCauMua.findByMaNguoiDungAndKhoaChongTrung(maNguoiDung, khoaChongTrung);
        if (banGhiCu.isPresent()) {
            return dungPhanHoiMuaHang(banGhiCu.get());
        }

        // Cơ chế giới hạn độ sâu hàng đợi tránh quá tải (QAS-05 / NFR-15)
        if (Boolean.TRUE.equals(yeuCau.hangDoiBatDongBo()) && soYeuCauDangChoHangDoi.get() >= doSauHangDoiToiDa) {
            throw NgoaiLeEfss.dichVuTamNgung("SYSTEM_BUSY",
                    "Hệ thống đang bận do lưu lượng mua tăng đột biến. Vui lòng thử lại sau ít giây.");
        }

        try {
            return thucThiMuaHangNguyenTu(maNguoiDung, yeuCau, khoaChongTrung);
        } catch (DataIntegrityViolationException xungDotDongThoi) {
            // Hai yêu cầu trùng khóa idempotencyKey chạy đồng thời -> trả về kết quả của luồng thành công thay vì lỗi HTTP 500
            return khoYeuCauMua.findByMaNguoiDungAndKhoaChongTrung(maNguoiDung, khoaChongTrung)
                    .map(this::dungPhanHoiMuaHang)
                    .orElseThrow(() -> xungDotDongThoi);
        }
    }

    /**
     * Thực thi đặt mua nguyên tử trong một giao dịch ACID duy nhất (khóa FOR UPDATE theo thứ tự tăng dần để chống deadlock).
     */
    @Transactional
    public Map<String, Object> thucThiMuaHangNguyenTu(Long maNguoiDung, YeuCauTaoMuaHang yeuCau, String khoaChongTrung) {
        Optional<ThucTheYeuCauMua> banGhiCu = khoYeuCauMua.findByMaNguoiDungAndKhoaChongTrung(maNguoiDung, khoaChongTrung);
        if (banGhiCu.isPresent()) {
            return dungPhanHoiMuaHang(banGhiCu.get());
        }

        Instant hienTai = Instant.now();
        Instant hetHanLuc = hienTai.plus(thoiHanGiuPhut, ChronoUnit.MINUTES);

        // 1. Tra cứu, gộp số lượng và sắp xếp tăng dần theo maMucChienDich để triệt tiêu deadlock
        Map<Long, Integer> soLuongTheoMuc = new TreeMap<>();
        Map<Long, ThongTinSanPhamChienDich> thongTinTheoMuc = new HashMap<>();

        for (MatHangDatMua dauVao : yeuCau.danhSachMatHang()) {
            ThongTinSanPhamChienDich thongTinMuc = xacDinhMucChienDich(dauVao);
            // BR-01: Chiến dịch bắt buộc phải ở trạng thái ACTIVE theo đồng hồ máy chủ
            if (!"ACTIVE".equals(thongTinMuc.trangThaiChienDich())
                    || (thongTinMuc.batDauChienDich() != null && hienTai.isBefore(thongTinMuc.batDauChienDich()))
                    || (thongTinMuc.ketThucChienDich() != null && hienTai.isAfter(thongTinMuc.ketThucChienDich()))) {
                throw NgoaiLeEfss.yeuCauKhongHopLe("CAMPAIGN_NOT_ACTIVE",
                        "Sản phẩm '" + thongTinMuc.tenSanPham() + "' hiện không nằm trong khung giờ Flash Sale đang mở bán.");
            }
            soLuongTheoMuc.merge(thongTinMuc.maMucChienDich(), dauVao.soLuong(), Integer::sum);
            thongTinTheoMuc.put(thongTinMuc.maMucChienDich(), thongTinMuc);
        }

        // 2. Tạo bản ghi yêu cầu mua hàng
        String nguonDatMua = (yeuCau.nguonDatMua() != null && !yeuCau.nguonDatMua().isBlank())
                ? yeuCau.nguonDatMua().trim().toUpperCase() : "BUY_NOW";
        ThucTheYeuCauMua yeuCauMoi = new ThucTheYeuCauMua();
        yeuCauMoi.datMaNguoiDung(maNguoiDung);
        yeuCauMoi.datKhoaChongTrung(khoaChongTrung);
        yeuCauMoi.datNguonDatMua(nguonDatMua);
        yeuCauMoi.datTrangThai("PROCESSING");
        yeuCauMoi.datThoiDiemTao(hienTai);
        ThucTheYeuCauMua yeuCauDaLuu = khoYeuCauMua.save(yeuCauMoi);

        List<CongGiaoTiepDonHang.DauVaoDongDonHang> danhSachDongDonHang = new ArrayList<>();

        // 3. Giữ tồn kho nguyên tử theo thứ tự khóa xác định (FOR UPDATE + BR-05 + BR-03)
        for (Map.Entry<Long, Integer> muc : soLuongTheoMuc.entrySet()) {
            Long maMucChienDich = muc.getKey();
            int soLuong = muc.getValue();
            ThongTinSanPhamChienDich thongTin = thongTinTheoMuc.get(maMucChienDich);

            ThucTheMucYeuCauMua mucYeuCau = new ThucTheMucYeuCauMua();
            mucYeuCau.datMaYeuCauMua(yeuCauDaLuu.layMaYeuCauMua());
            mucYeuCau.datMaMucChienDich(maMucChienDich);
            mucYeuCau.datSoLuongYeuCau(soLuong);
            khoMucYeuCauMua.save(mucYeuCau);

            congTonKho.giuHangNguyenTu(
                    maNguoiDung,
                    yeuCauDaLuu.layMaYeuCauMua(),
                    maMucChienDich,
                    thongTin.maSanPham(),
                    thongTin.tenSanPham(),
                    soLuong,
                    thongTin.gioiHanMoiNguoi(),
                    hetHanLuc
            );

            // BR-02: Máy chủ chốt cứng mức giá khuyến mãi hợp lệ vào từng dòng đơn hàng
            danhSachDongDonHang.add(new CongGiaoTiepDonHang.DauVaoDongDonHang(
                    thongTin.maSanPham(),
                    maMucChienDich,
                    thongTin.maSku(),
                    thongTin.tenSanPham(),
                    soLuong,
                    thongTin.giaGoc(),
                    thongTin.giaKhuyenMai()
            ));
        }

        // 4. Tạo đơn hàng trạng thái PENDING_PAYMENT với thời hạn giữ 10 phút trong cùng giao dịch ACID (BR-07)
        DuLieuDonHang donHang = congDonHang.taoDonHang(new CongGiaoTiepDonHang.LenhTaoDonHang(
                maNguoiDung,
                yeuCauDaLuu.layMaYeuCauMua(),
                hetHanLuc,
                danhSachDongDonHang
        ));

        // 5. Gắn mã đơn hàng cho các lượt giữ kho và cập nhật yêu cầu mua thành SUCCEEDED
        congTonKho.ganDonHangChoLuotGiu(yeuCauDaLuu.layMaYeuCauMua(), donHang.maDonHang());
        yeuCauDaLuu.datMaDonHang(donHang.maDonHang());
        yeuCauDaLuu.datTrangThai("SUCCEEDED");
        yeuCauDaLuu.datThoiDiemXuLy(Instant.now());
        khoYeuCauMua.save(yeuCauDaLuu);

        // 6. Xóa sạch giỏ hàng phía máy chủ nếu đơn được tạo từ giỏ hàng
        if ("CART".equals(nguonDatMua)) {
            khoGioHang.findByMaNguoiDung(maNguoiDung)
                    .ifPresent(gioHang -> khoMucGioHang.deleteByMaGioHang(gioHang.layMaGioHang()));
        }

        // 7. Ghi nhật ký kiểm toán và đẩy sự kiện vào Outbox
        dichVuNhatKyKiemToan.ghiNhatKy(maNguoiDung, null, "CREATE_RESERVATION", "Order", String.valueOf(donHang.maDonHang()),
                null, Map.of(
                        "purchaseRequestId", yeuCauDaLuu.layMaYeuCauMua(),
                        "orderCode", donHang.soDonHang(),
                        "totalAmount", donHang.tongThanhToan(),
                        "idempotencyKey", khoaChongTrung
                ),
                "Giữ hàng 10 phút và khởi tạo đơn " + donHang.soDonHang() + " (ACID + FOR UPDATE)");

        dichVuOutbox.duaVaoHangDoi("Purchase", String.valueOf(yeuCauDaLuu.layMaYeuCauMua()), "reservation_created", Map.of(
                "reservationId", yeuCauDaLuu.layMaYeuCauMua(),
                "orderId", donHang.maDonHang(),
                "userId", maNguoiDung
        ));
        dichVuOutbox.duaVaoHangDoi("Order", String.valueOf(donHang.maDonHang()), "order_created", Map.of(
                "orderId", donHang.maDonHang(),
                "orderCode", donHang.soDonHang(),
                "userId", maNguoiDung,
                "totalAmount", donHang.tongThanhToan()
        ));

        if (batRabbit && mauRabbit != null) {
            try {
                mauRabbit.convertAndSend(CauHinhRabbitMq.TRAO_DOI_SU_KIEN_EFSS, "purchase.request",
                        "{\"purchaseRequestId\":" + yeuCauDaLuu.layMaYeuCauMua() + ",\"orderId\":" + donHang.maDonHang() + "}");
            } catch (Exception ignored) {
            }
        }

        return dungPhanHoiMuaHang(yeuCauDaLuu);
    }

    /**
     * Hỗ trợ tương thích ngược cho POST /orders (trả về đơn hàng đã gắn sẵn với mã giữ chỗ).
     */
    @Transactional(readOnly = true)
    public DuLieuDonHang layHoacXacNhanDonTuGiuCho(Long maNguoiDung, Long maGiuCho) {
        ThucTheYeuCauMua yeuCau = khoYeuCauMua.findById(maGiuCho)
                .orElseThrow(() -> NgoaiLeEfss.khongTimThay("Không tìm thấy phiên giữ chỗ #" + maGiuCho));
        if (!yeuCau.layMaNguoiDung().equals(maNguoiDung)) {
            throw NgoaiLeEfss.khongCoQuyen("Bạn không có quyền truy cập phiên giữ chỗ này");
        }
        DuLieuDonHang donHang = congDonHang.timTheoMaYeuCauMua(yeuCau.layMaYeuCauMua())
                .orElseThrow(() -> NgoaiLeEfss.khongTimThay("Chưa có đơn hàng cho phiên giữ chỗ #" + maGiuCho));
        if (!"PENDING_PAYMENT".equals(donHang.trangThai()) && !"PAID".equals(donHang.trangThai())) {
            throw NgoaiLeEfss.yeuCauKhongHopLe("Phiên giữ chỗ/đơn hàng đang ở trạng thái " + donHang.trangThai());
        }
        return donHang;
    }

    /**
     * Hủy đơn hàng / phiên giữ chỗ và hoàn trả tồn kho ngay lập tức (BR-08, TC09, TC10, TC11).
     */
    @Transactional
    public DuLieuDonHang huyDonHang(ThongTinNguoiDungHienTai nguoiThucHien, Long maDonHang) {
        DuLieuDonHang donHang = congDonHang.timTheoMaDeCapNhat(maDonHang)
                .orElseThrow(() -> NgoaiLeEfss.khongTimThay("Không tìm thấy đơn hàng #" + maDonHang));

        boolean laQuanTriHoacVanHanh = nguoiThucHien.vaiTro() == VaiTro.ADMIN || nguoiThucHien.vaiTro() == VaiTro.OPERATIONS;
        if (!donHang.maNguoiDung().equals(nguoiThucHien.maNguoiDung()) && !laQuanTriHoacVanHanh) {
            throw NgoaiLeEfss.khongCoQuyen("Bạn không có quyền hủy đơn hàng này");
        }
        if (!"PENDING_PAYMENT".equals(donHang.trangThai())) {
            throw NgoaiLeEfss.yeuCauKhongHopLe("Không thể hủy đơn hàng ở trạng thái " + donHang.trangThai());
        }

        DuLieuDonHang donDaHuy = congDonHang.chuyenTrangThaiTuChoThanhToan(maDonHang, "CANCELLED");
        List<DuLieuTonKho> danhSachTonHoan = congTonKho.nhaGiuHangChoDon(maDonHang, "CANCELLED");

        Map<Long, Long> maSanPhamTheoMuc = donHang.danhSachMatHang().stream()
                .collect(Collectors.toMap(DuLieuDongDonHang::maMucChienDich, DuLieuDongDonHang::maSanPham, (a, b) -> a));

        for (DuLieuTonKho tonKho : danhSachTonHoan) {
            Long maSanPham = maSanPhamTheoMuc.get(tonKho.maMucChienDich());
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

        dichVuNhatKyKiemToan.ghiNhatKy(nguoiThucHien.maNguoiDung(), null, "CANCEL_ORDER", "Order", String.valueOf(maDonHang),
                Map.of("status", "PENDING_PAYMENT"), Map.of("status", "CANCELLED"),
                "Hủy đơn hàng " + donHang.soDonHang() + " và hoàn trả tồn kho ngay lập tức");

        dichVuOutbox.duaVaoHangDoi("Order", String.valueOf(maDonHang), "order_cancelled", Map.of(
                "orderId", maDonHang,
                "reservationId", donHang.maYeuCauMua()
        ));
        dichVuOutbox.duaVaoHangDoi("Purchase", String.valueOf(donHang.maYeuCauMua()), "reservation_released", Map.of(
                "reservationId", donHang.maYeuCauMua(),
                "reason", "cancelled"
        ));

        return donDaHuy;
    }

    /**
     * Hủy đơn hàng theo mã phiên giữ chỗ (tương thích ngược).
     */
    @Transactional
    public Map<String, Object> huyTheoMaGiuCho(ThongTinNguoiDungHienTai nguoiThucHien, Long maGiuCho) {
        ThucTheYeuCauMua yeuCau = khoYeuCauMua.findById(maGiuCho)
                .orElseThrow(() -> NgoaiLeEfss.khongTimThay("Không tìm thấy phiên giữ chỗ #" + maGiuCho));
        boolean laQuanTriHoacVanHanh = nguoiThucHien.vaiTro() == VaiTro.ADMIN || nguoiThucHien.vaiTro() == VaiTro.OPERATIONS;
        if (!yeuCau.layMaNguoiDung().equals(nguoiThucHien.maNguoiDung()) && !laQuanTriHoacVanHanh) {
            throw NgoaiLeEfss.khongCoQuyen("Bạn không có quyền hủy phiên giữ chỗ này");
        }
        DuLieuDonHang donHang = congDonHang.timTheoMaYeuCauMua(yeuCau.layMaYeuCauMua())
                .orElseThrow(() -> NgoaiLeEfss.khongTimThay("Không tìm thấy đơn hàng liên kết"));
        DuLieuDonHang donDaHuy = huyDonHang(nguoiThucHien, donHang.maDonHang());
        return Map.of("id", yeuCau.layMaYeuCauMua(), "status", "CANCELLED", "order", donDaHuy);
    }

    /**
     * Đánh dấu hết hạn một đơn hàng PENDING_PAYMENT quá hạn và hoàn kho trong 1 giao dịch ACID (do TacVuQuetQuaHan gọi).
     */
    @Transactional
    public boolean hetHanDonHangNguyenTu(Long maDonHang) {
        Optional<DuLieuDonHang> donDaKhoaOpt = congDonHang.timTheoMaDeCapNhat(maDonHang);
        if (donDaKhoaOpt.isEmpty()) return false;
        DuLieuDonHang donHang = donDaKhoaOpt.get();
        if (!"PENDING_PAYMENT".equals(donHang.trangThai()) || !donHang.hanThanhToan().isBefore(Instant.now())) {
            return false;
        }

        congDonHang.chuyenTrangThaiTuChoThanhToan(maDonHang, "EXPIRED");
        List<DuLieuTonKho> danhSachTonHoan = congTonKho.nhaGiuHangChoDon(maDonHang, "EXPIRED");

        Map<Long, Long> maSanPhamTheoMuc = donHang.danhSachMatHang().stream()
                .collect(Collectors.toMap(DuLieuDongDonHang::maMucChienDich, DuLieuDongDonHang::maSanPham, (a, b) -> a));

        for (DuLieuTonKho tonKho : danhSachTonHoan) {
            Long maSanPham = maSanPhamTheoMuc.get(tonKho.maMucChienDich());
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

        dichVuNhatKyKiemToan.ghiNhatKy(donHang.maNguoiDung(), null, "ORDER_EXPIRED", "Order", String.valueOf(maDonHang),
                Map.of("status", "PENDING_PAYMENT"), Map.of("status", "EXPIRED"),
                "Hết thời hạn giữ hàng 10 phút, tự động hủy đơn và hoàn kho (<= 30s)");

        dichVuOutbox.duaVaoHangDoi("Order", String.valueOf(maDonHang), "order_expired", Map.of(
                "orderId", maDonHang,
                "reservationId", donHang.maYeuCauMua()
        ));
        dichVuOutbox.duaVaoHangDoi("Purchase", String.valueOf(donHang.maYeuCauMua()), "reservation_expired", Map.of(
                "reservationId", donHang.maYeuCauMua()
        ));
        nhatKy.info("Đã hết hạn đơn hàng #{} ({}) và hoàn trả {} dòng tồn kho", maDonHang, donHang.soDonHang(), danhSachTonHoan.size());
        return true;
    }

    // ---- Truy vấn danh sách giữ chỗ và đơn hàng của người dùng ----

    public List<Map<String, Object>> layDanhSachGiuChoKemDonHang(Long maNguoiDung) {
        List<ThucTheYeuCauMua> danhSachYeuCau = khoYeuCauMua.findByMaNguoiDungOrderByThoiDiemTaoDesc(maNguoiDung);
        List<Map<String, Object>> ketQua = new ArrayList<>();
        for (ThucTheYeuCauMua yeuCau : danhSachYeuCau) {
            ketQua.add(dungPhanHoiMuaHang(yeuCau));
        }
        return ketQua;
    }

    public Map<String, Object> layChiTietGiuCho(Long maNguoiDung, VaiTro vaiTro, Long maGiuCho) {
        ThucTheYeuCauMua yeuCau = khoYeuCauMua.findById(maGiuCho)
                .orElseThrow(() -> NgoaiLeEfss.khongTimThay("Không tìm thấy phiên giữ chỗ #" + maGiuCho));
        if (!yeuCau.layMaNguoiDung().equals(maNguoiDung) && vaiTro != VaiTro.ADMIN && vaiTro != VaiTro.OPERATIONS) {
            throw NgoaiLeEfss.khongCoQuyen("Bạn không có quyền xem phiên giữ chỗ này");
        }
        return dungPhanHoiMuaHang(yeuCau);
    }

    // ---- Nghiệp vụ Giỏ hàng phía máy chủ (carts, cart_items) ----

    public Map<String, Object> layGioHang(Long maNguoiDung) {
        Optional<ThucTheGioHang> gioHangOpt = khoGioHang.findByMaNguoiDung(maNguoiDung);
        if (gioHangOpt.isEmpty()) {
            return Map.of("items", List.of(), "itemCount", 0);
        }
        List<ThucTheMucGioHang> danhSachMucTho = khoMucGioHang.findByMaGioHangOrderByMaMucGioHangAsc(gioHangOpt.get().layMaGioHang());
        List<Map<String, Object>> danhSachDayDu = new ArrayList<>();
        int tongSoLuong = 0;
        for (ThucTheMucGioHang mucGio : danhSachMucTho) {
            Optional<ThongTinSanPhamChienDich> thongTin = congChienDich.timMucTheoMaMucChienDich(mucGio.layMaMucChienDich());
            if (thongTin.isPresent()) {
                danhSachDayDu.add(Map.of(
                        "id", mucGio.layMaMucGioHang(),
                        "quantity", mucGio.laySoLuong(),
                        "product", thongTin.get()
                ));
                tongSoLuong += mucGio.laySoLuong();
            }
        }
        return Map.of("id", gioHangOpt.get().layMaGioHang(), "items", danhSachDayDu, "itemCount", tongSoLuong);
    }

    @Transactional
    public Map<String, Object> themVaoGioHang(Long maNguoiDung, YeuCauThemVaoGioHang yeuCau) {
        // BR-04: Thêm vào giỏ hàng CHƯA thực hiện giữ tồn kho
        ThongTinSanPhamChienDich thongTinMuc = xacDinhMucChienDich(
                new MatHangDatMua(yeuCau.maSanPham(), yeuCau.maMucChienDich(), yeuCau.soLuong())
        );
        ThucTheGioHang gioHang = khoGioHang.findByMaNguoiDung(maNguoiDung).orElseGet(() -> {
            ThucTheGioHang gioMoi = new ThucTheGioHang();
            gioMoi.datMaNguoiDung(maNguoiDung);
            gioMoi.datThoiDiemCapNhat(Instant.now());
            return khoGioHang.save(gioMoi);
        });
        ThucTheMucGioHang mucHienCo = khoMucGioHang
                .findByMaGioHangAndMaMucChienDich(gioHang.layMaGioHang(), thongTinMuc.maMucChienDich())
                .orElse(null);
        if (mucHienCo != null) {
            mucHienCo.datSoLuong(mucHienCo.laySoLuong() + yeuCau.soLuong());
            khoMucGioHang.save(mucHienCo);
        } else {
            ThucTheMucGioHang mucMoi = new ThucTheMucGioHang();
            mucMoi.datMaGioHang(gioHang.layMaGioHang());
            mucMoi.datMaSanPham(thongTinMuc.maSanPham());
            mucMoi.datMaMucChienDich(thongTinMuc.maMucChienDich());
            mucMoi.datSoLuong(yeuCau.soLuong());
            khoMucGioHang.save(mucMoi);
        }
        gioHang.datThoiDiemCapNhat(Instant.now());
        khoGioHang.save(gioHang);
        return layGioHang(maNguoiDung);
    }

    @Transactional
    public Map<String, Object> capNhatMucGioHang(Long maNguoiDung, Long maMucGioHang, int soLuong) {
        ThucTheGioHang gioHang = khoGioHang.findByMaNguoiDung(maNguoiDung)
                .orElseThrow(() -> NgoaiLeEfss.khongTimThay("Giỏ hàng trống"));
        ThucTheMucGioHang muc = khoMucGioHang.findById(maMucGioHang)
                .orElseThrow(() -> NgoaiLeEfss.khongTimThay("Không tìm thấy sản phẩm trong giỏ"));
        if (!muc.layMaGioHang().equals(gioHang.layMaGioHang())) {
            throw NgoaiLeEfss.khongCoQuyen("Không có quyền chỉnh sửa giỏ hàng này");
        }
        if (soLuong <= 0) {
            khoMucGioHang.delete(muc);
        } else {
            muc.datSoLuong(soLuong);
            khoMucGioHang.save(muc);
        }
        return layGioHang(maNguoiDung);
    }

    @Transactional
    public Map<String, Object> xoaSachGioHang(Long maNguoiDung) {
        khoGioHang.findByMaNguoiDung(maNguoiDung)
                .ifPresent(gioHang -> khoMucGioHang.deleteByMaGioHang(gioHang.layMaGioHang()));
        return Map.of("items", List.of(), "itemCount", 0);
    }

    // ---- CongGiaoTiepMuaHang (API công khai của mô-đun Mua hàng) ----

    @Override
    public long demTatCaYeuCau() {
        return khoYeuCauMua.count();
    }

    @Override
    public long demTheoTrangThai(String trangThai) {
        return khoYeuCauMua.countByTrangThai(trangThai);
    }

    @Override
    public List<DuLieuYeuCauMua> layYeuCauGanDay(int gioiHan) {
        return khoYeuCauMua.findByOrderByThoiDiemTaoDesc(PageRequest.of(0, Math.min(gioiHan, 200)))
                .stream()
                .map(yc -> new DuLieuYeuCauMua(
                        yc.layMaYeuCauMua(), yc.layMaNguoiDung(), yc.layKhoaChongTrung(), yc.layNguonDatMua(),
                        yc.layTrangThai(), yc.layLyDoThatBai(), yc.layMaDonHang(), yc.layThoiDiemXuLy(), yc.layThoiDiemTao()
                )).toList();
    }

    // ---- Các hàm hỗ trợ nội bộ ----

    private ThongTinSanPhamChienDich xacDinhMucChienDich(MatHangDatMua dauVao) {
        if (dauVao.maMucChienDich() != null) {
            return congChienDich.timMucTheoMaMucChienDich(dauVao.maMucChienDich())
                    .orElseThrow(() -> NgoaiLeEfss.khongTimThay("Không tìm thấy mặt hàng chiến dịch #" + dauVao.maMucChienDich()));
        }
        if (dauVao.maSanPham() != null) {
            return congChienDich.timMucDangMoTheoMaSanPham(dauVao.maSanPham())
                    .orElseThrow(() -> NgoaiLeEfss.yeuCauKhongHopLe("PRODUCT_NOT_IN_ACTIVE_CAMPAIGN",
                            "Sản phẩm #" + dauVao.maSanPham() + " hiện không nằm trong chiến dịch Flash Sale đang diễn ra."));
        }
        throw NgoaiLeEfss.yeuCauKhongHopLe("Thiếu productId hoặc campaignItemId");
    }

    private Map<String, Object> dungPhanHoiMuaHang(ThucTheYeuCauMua yeuCau) {
        DuLieuDonHang donHang = congDonHang.timTheoMaYeuCauMua(yeuCau.layMaYeuCauMua()).orElse(null);
        List<DuLieuGiuHang> danhSachGiu = congTonKho.timLuotGiuTheoYeuCauMua(yeuCau.layMaYeuCauMua());
        Instant hetHanLuc = donHang != null ? donHang.hanThanhToan()
                : (!danhSachGiu.isEmpty() ? danhSachGiu.get(0).hetHanLuc() : yeuCau.layThoiDiemTao().plus(thoiHanGiuPhut, ChronoUnit.MINUTES));

        // Ánh xạ trạng thái giữ chỗ nhất quán cho giao diện Frontend
        String trangThaiGiuCho;
        if (donHang == null) {
            trangThaiGiuCho = "SUCCEEDED".equals(yeuCau.layTrangThai()) ? "ACTIVE" : "CANCELLED";
        } else {
            trangThaiGiuCho = switch (donHang.trangThai()) {
                case "PENDING_PAYMENT" -> "ACTIVE";
                case "PAID" -> "COMPLETED";
                case "EXPIRED" -> "EXPIRED";
                default -> "CANCELLED";
            };
        }

        List<Map<String, Object>> danhSachMatHang = new ArrayList<>();
        if (donHang != null) {
            for (DuLieuDongDonHang dong : donHang.danhSachMatHang()) {
                Map<String, Object> banDoMatHang = new LinkedHashMap<>();
                banDoMatHang.put("id", dong.maDongDonHang());
                banDoMatHang.put("productId", dong.maSanPham());
                banDoMatHang.put("campaignItemId", dong.maMucChienDich());
                banDoMatHang.put("quantity", dong.soLuong());
                banDoMatHang.put("lockedUnitPrice", dong.donGiaChot());
                banDoMatHang.put("originalUnitPrice", dong.donGiaGoc());
                banDoMatHang.put("product", Map.of(
                        "id", dong.maSanPham(),
                        "name", dong.tenSanPham(),
                        "skuCode", dong.maSku(),
                        "price", dong.donGiaChot(),
                        "originalPrice", dong.donGiaGoc()
                ));
                danhSachMatHang.add(banDoMatHang);
            }
        }

        Map<String, Object> ketQua = new LinkedHashMap<>();
        ketQua.put("id", yeuCau.layMaYeuCauMua());
        ketQua.put("purchaseRequestId", yeuCau.layMaYeuCauMua());
        ketQua.put("userId", yeuCau.layMaNguoiDung());
        ketQua.put("idempotencyKey", yeuCau.layKhoaChongTrung());
        ketQua.put("sourceType", yeuCau.layNguonDatMua());
        ketQua.put("requestStatus", yeuCau.layTrangThai());
        ketQua.put("status", trangThaiGiuCho);
        ketQua.put("expiresAt", hetHanLuc);
        ketQua.put("createdAt", yeuCau.layThoiDiemTao());
        ketQua.put("items", danhSachMatHang);
        ketQua.put("order", donHang);
        return ketQua;
    }
}
