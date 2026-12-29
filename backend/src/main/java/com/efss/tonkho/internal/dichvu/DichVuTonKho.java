package com.efss.tonkho.internal.dichvu;

import com.efss.dungchung.DichVuBoDem;
import com.efss.dungchung.DichVuNhatKyKiemToan;
import com.efss.dungchung.DichVuOutbox;
import com.efss.dungchung.NgoaiLeEfss;
import com.efss.tonkho.CongGiaoTiepTonKho;
import com.efss.tonkho.DuLieuGiuHang;
import com.efss.tonkho.DuLieuTonKho;
import com.efss.tonkho.internal.kholuutru.KhoLuuTruGiuHang;
import com.efss.tonkho.internal.kholuutru.KhoLuuTruTonKhoChienDich;
import com.efss.tonkho.internal.mohinh.ThucTheGiuHang;
import com.efss.tonkho.internal.mohinh.ThucTheTonKhoChienDich;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Dịch vụ nghiệp vụ cốt lõi của mô-đun Tồn kho & Giữ hàng.
 * Thực thi khóa bi quan SELECT ... FOR UPDATE, chống bán vượt tồn (BR-03, NFR-18) và kiểm soát giới hạn mua (BR-05).
 */
@Service
public class DichVuTonKho implements CongGiaoTiepTonKho {
    private final KhoLuuTruTonKhoChienDich khoTonKho;
    private final KhoLuuTruGiuHang khoGiuHang;
    private final DichVuNhatKyKiemToan dichVuNhatKy;
    private final DichVuOutbox dichVuOutbox;
    private final DichVuBoDem dichVuBoDem;

    public DichVuTonKho(
            KhoLuuTruTonKhoChienDich khoTonKho,
            KhoLuuTruGiuHang khoGiuHang,
            DichVuNhatKyKiemToan dichVuNhatKy,
            DichVuOutbox dichVuOutbox,
            DichVuBoDem dichVuBoDem
    ) {
        this.khoTonKho = khoTonKho;
        this.khoGiuHang = khoGiuHang;
        this.dichVuNhatKy = dichVuNhatKy;
        this.dichVuOutbox = dichVuOutbox;
        this.dichVuBoDem = dichVuBoDem;
    }

    @Override
    @Transactional
    public DuLieuTonKho khoiTaoTonKho(Long maMucChienDich, int soLuongPhanBo, int soLuongDaBanBanDau) {
        if (soLuongPhanBo < 0 || soLuongDaBanBanDau < 0 || soLuongDaBanBanDau > soLuongPhanBo) {
            throw NgoaiLeEfss.yeuCauKhongHopLe("Số lượng phân bổ tồn kho không hợp lệ");
        }
        return khoTonKho.findByMaMucChienDich(maMucChienDich)
                .map(this::chuyenSangDuLieuTonKho)
                .orElseGet(() -> {
                    ThucTheTonKhoChienDich tonKho = new ThucTheTonKhoChienDich();
                    tonKho.datMaMucChienDich(maMucChienDich);
                    tonKho.datSoLuongPhanBo(soLuongPhanBo);
                    tonKho.datTonKhaDung(soLuongPhanBo - soLuongDaBanBanDau);
                    tonKho.datDangGiu(0);
                    tonKho.datDaBan(soLuongDaBanBanDau);
                    tonKho.datThoiDiemCapNhat(Instant.now());
                    return chuyenSangDuLieuTonKho(khoTonKho.save(tonKho));
                });
    }

    @Override
    @Transactional
    public DuLieuTonKho dieuChinhPhanBo(
            Long maNguoiThucHien,
            Long maChienDich,
            Long maMucChienDich,
            Long maSanPham,
            int soLuongPhanBoMoi
    ) {
        ThucTheTonKhoChienDich tonKho = khoTonKho.timTheoMaMucChienDichDeCapNhat(maMucChienDich)
                .orElseThrow(() -> NgoaiLeEfss.khongTimThay("Không tìm thấy tồn kho cho mặt hàng chiến dịch #" + maMucChienDich));

        // BR-03: soLuongPhanBoMoi >= dangGiu + daBan
        int daCamKet = tonKho.layDangGiu() + tonKho.layDaBan();
        if (soLuongPhanBoMoi < daCamKet) {
            throw NgoaiLeEfss.yeuCauKhongHopLe("BR_03_VIOLATION",
                    "Số lượng phân bổ mới (" + soLuongPhanBoMoi + ") không được nhỏ hơn tổng số đang giữ + đã bán (" + daCamKet + ")");
        }

        Map<String, Object> duLieuCu = Map.of(
                "allocatedQty", tonKho.laySoLuongPhanBo(),
                "remainingQty", tonKho.layTonKhaDung()
        );
        tonKho.datSoLuongPhanBo(soLuongPhanBoMoi);
        tonKho.datTonKhaDung(soLuongPhanBoMoi - daCamKet);
        tonKho.datThoiDiemCapNhat(Instant.now());
        ThucTheTonKhoChienDich daLuu = khoTonKho.save(tonKho);

        dichVuNhatKy.ghiNhatKy(
                maNguoiThucHien, maChienDich, "ADMIN_ADJUST_ALLOCATION", "CampaignInventory",
                String.valueOf(daLuu.layMaTonKho()),
                duLieuCu,
                Map.of("allocatedQty", daLuu.laySoLuongPhanBo(), "remainingQty", daLuu.layTonKhaDung()),
                "Điều chỉnh phân bổ tồn kho chiến dịch sang " + soLuongPhanBoMoi
        );

        dichVuOutbox.duaVaoHangDoi("Inventory", String.valueOf(daLuu.layMaTonKho()), "stock_updated", Map.of(
                "productId", maSanPham,
                "campaignItemId", maMucChienDich,
                "availableStock", daLuu.layTonKhaDung(),
                "reservedStock", daLuu.layDangGiu(),
                "soldStock", daLuu.layDaBan()
        ));
        dichVuBoDem.xoaSauKhiCamKet("products:", "campaigns:");
        return chuyenSangDuLieuTonKho(daLuu);
    }

    @Override
    @Transactional
    public DuLieuTonKho nhapThemKho(
            Long maNguoiThucHien,
            Long maChienDich,
            Long maMucChienDich,
            Long maSanPham,
            int soLuongThem
    ) {
        if (soLuongThem <= 0) {
            throw NgoaiLeEfss.yeuCauKhongHopLe("Số lượng nhập thêm phải lớn hơn 0");
        }
        ThucTheTonKhoChienDich tonKho = khoTonKho.timTheoMaMucChienDichDeCapNhat(maMucChienDich)
                .orElseThrow(() -> NgoaiLeEfss.khongTimThay("Không tìm thấy tồn kho cho mặt hàng chiến dịch #" + maMucChienDich));

        Map<String, Object> duLieuCu = Map.of(
                "allocatedQty", tonKho.laySoLuongPhanBo(),
                "remainingQty", tonKho.layTonKhaDung()
        );
        tonKho.datSoLuongPhanBo(tonKho.laySoLuongPhanBo() + soLuongThem);
        tonKho.datTonKhaDung(tonKho.layTonKhaDung() + soLuongThem);
        tonKho.datThoiDiemCapNhat(Instant.now());
        ThucTheTonKhoChienDich daLuu = khoTonKho.save(tonKho);

        dichVuNhatKy.ghiNhatKy(
                maNguoiThucHien, maChienDich, "ADMIN_RESTOCK", "CampaignInventory",
                String.valueOf(daLuu.layMaTonKho()),
                duLieuCu,
                Map.of("allocatedQty", daLuu.laySoLuongPhanBo(), "remainingQty", daLuu.layTonKhaDung()),
                "Nhập thêm +" + soLuongThem + " suất tồn kho Flash Sale (FOR UPDATE)"
        );

        dichVuOutbox.duaVaoHangDoi("Inventory", String.valueOf(daLuu.layMaTonKho()), "stock_updated", Map.of(
                "productId", maSanPham,
                "campaignItemId", maMucChienDich,
                "availableStock", daLuu.layTonKhaDung(),
                "reservedStock", daLuu.layDangGiu(),
                "soldStock", daLuu.layDaBan()
        ));
        dichVuBoDem.xoaSauKhiCamKet("products:", "campaigns:");
        return chuyenSangDuLieuTonKho(daLuu);
    }

    /**
     * Giữ hàng nguyên tử chống bán vượt tồn (BR-03, BR-05, NFR-18):
     * Phải được gọi trong một giao dịch; bên gọi cần sắp xếp các mặt hàng theo maMucChienDich tăng dần để tránh deadlock.
     */
    @Override
    @Transactional
    public DuLieuGiuHang giuHangNguyenTu(
            Long maNguoiDung,
            Long maYeuCauMua,
            Long maMucChienDich,
            Long maSanPham,
            String tenSanPham,
            int soLuong,
            int gioiHanMoiNguoi,
            Instant hetHanLuc
    ) {
        if (soLuong <= 0) {
            throw NgoaiLeEfss.yeuCauKhongHopLe("Số lượng mua phải lớn hơn 0");
        }

        // 1. Khóa ghi bi quan (SELECT ... FOR UPDATE)
        ThucTheTonKhoChienDich tonKho = khoTonKho.timTheoMaMucChienDichDeCapNhat(maMucChienDich)
                .orElseThrow(() -> NgoaiLeEfss.khongTimThay("Không tìm thấy tồn kho cho sản phẩm chiến dịch #" + maMucChienDich));

        // 2. BR-05: Giới hạn mua trên mỗi tài khoản (đang giữ + đã bán + yêu cầu <= gioiHanMoiNguoi)
        int daChiem = khoGiuHang.tongSoLuongDaChiemTheoNguoiDungVaMuc(maNguoiDung, maMucChienDich);
        if (daChiem + soLuong > gioiHanMoiNguoi) {
            throw NgoaiLeEfss.yeuCauKhongHopLe("PURCHASE_LIMIT_EXCEEDED",
                    "Vượt giới hạn mua của sản phẩm '" + tenSanPham + "': tối đa " + gioiHanMoiNguoi
                            + " suất/tài khoản (bạn đã giữ/mua " + daChiem + " suất).");
        }

        // 3. BR-03 & NFR-18: Kiểm tra chống bán vượt tồn kho
        if (tonKho.layTonKhaDung() < soLuong) {
            throw NgoaiLeEfss.yeuCauKhongHopLe("OUT_OF_STOCK",
                    "Hết hàng hoặc không đủ tồn kho! '" + tenSanPham + "' chỉ còn "
                            + tonKho.layTonKhaDung() + " suất, bạn yêu cầu " + soLuong + ".");
        }

        // 4. Cập nhật tồn kho nguyên tử bảo toàn bất biến: tonKhaDung + dangGiu + daBan = soLuongPhanBo
        tonKho.datTonKhaDung(tonKho.layTonKhaDung() - soLuong);
        tonKho.datDangGiu(tonKho.layDangGiu() + soLuong);
        tonKho.datThoiDiemCapNhat(Instant.now());
        ThucTheTonKhoChienDich tonKhoDaLuu = khoTonKho.save(tonKho);

        // 5. Tạo phiên giữ hàng (TTL 10 phút)
        ThucTheGiuHang phienGiu = new ThucTheGiuHang();
        phienGiu.datMaMucChienDich(maMucChienDich);
        phienGiu.datMaNguoiDung(maNguoiDung);
        phienGiu.datMaYeuCauMua(maYeuCauMua);
        phienGiu.datSoLuong(soLuong);
        phienGiu.datTrangThai("ACTIVE");
        phienGiu.datHetHanLuc(hetHanLuc);
        phienGiu.datThoiDiemTao(Instant.now());
        ThucTheGiuHang phienGiuDaLuu = khoGiuHang.save(phienGiu);

        // 6. Ghi sự kiện vào hàng đợi Transactional Outbox và xóa bộ đệm đọc sau khi cam kết
        dichVuOutbox.duaVaoHangDoi("Inventory", String.valueOf(tonKhoDaLuu.layMaTonKho()), "stock_updated", Map.of(
                "productId", maSanPham,
                "campaignItemId", maMucChienDich,
                "availableStock", tonKhoDaLuu.layTonKhaDung(),
                "reservedStock", tonKhoDaLuu.layDangGiu(),
                "soldStock", tonKhoDaLuu.layDaBan()
        ));
        dichVuBoDem.xoaSauKhiCamKet("products:", "campaigns:");

        return chuyenSangDuLieuGiuHang(phienGiuDaLuu);
    }

    @Override
    @Transactional
    public void ganDonHangChoLuotGiu(Long maYeuCauMua, Long maDonHang) {
        List<ThucTheGiuHang> danhSachGiu = khoGiuHang.timTheoMaYeuCauMuaDeCapNhat(maYeuCauMua);
        for (ThucTheGiuHang phienGiu : danhSachGiu) {
            phienGiu.datMaDonHang(maDonHang);
            khoGiuHang.save(phienGiu);
        }
    }

    @Override
    @Transactional
    public List<DuLieuTonKho> xacNhanGiuHangChoDon(Long maDonHang) {
        List<ThucTheGiuHang> danhSachGiu = khoGiuHang.timTheoMaDonHangDeCapNhat(maDonHang);
        List<DuLieuTonKho> danhSachCapNhat = new ArrayList<>();
        for (ThucTheGiuHang phienGiu : danhSachGiu) {
            if (!"ACTIVE".equals(phienGiu.layTrangThai())) {
                continue;
            }
            ThucTheTonKhoChienDich tonKho = khoTonKho.timTheoMaMucChienDichDeCapNhat(phienGiu.layMaMucChienDich())
                    .orElseThrow(() -> NgoaiLeEfss.khongTimThay("Không tìm thấy tồn kho chiến dịch #" + phienGiu.layMaMucChienDich()));
            int soLuongChuyen = Math.min(tonKho.layDangGiu(), phienGiu.laySoLuong());
            tonKho.datDangGiu(tonKho.layDangGiu() - soLuongChuyen);
            tonKho.datDaBan(tonKho.layDaBan() + soLuongChuyen);
            tonKho.datThoiDiemCapNhat(Instant.now());
            ThucTheTonKhoChienDich daLuu = khoTonKho.save(tonKho);
            phienGiu.datTrangThai("CONFIRMED");
            khoGiuHang.save(phienGiu);
            danhSachCapNhat.add(chuyenSangDuLieuTonKho(daLuu));
        }
        if (!danhSachCapNhat.isEmpty()) {
            dichVuBoDem.xoaSauKhiCamKet("products:", "campaigns:");
        }
        return danhSachCapNhat;
    }

    @Override
    @Transactional
    public List<DuLieuTonKho> nhaGiuHangChoDon(Long maDonHang, String trangThaiDich) {
        List<ThucTheGiuHang> danhSachGiu = khoGiuHang.timTheoMaDonHangDeCapNhat(maDonHang);
        return nhaGiuHangNoiBo(danhSachGiu, trangThaiDich);
    }

    @Override
    @Transactional
    public List<DuLieuTonKho> nhaGiuHangChoYeuCauMua(Long maYeuCauMua, String trangThaiDich) {
        List<ThucTheGiuHang> danhSachGiu = khoGiuHang.timTheoMaYeuCauMuaDeCapNhat(maYeuCauMua);
        return nhaGiuHangNoiBo(danhSachGiu, trangThaiDich);
    }

    private List<DuLieuTonKho> nhaGiuHangNoiBo(List<ThucTheGiuHang> danhSachGiu, String trangThaiDich) {
        List<DuLieuTonKho> danhSachCapNhat = new ArrayList<>();
        Instant hienTai = Instant.now();
        for (ThucTheGiuHang phienGiu : danhSachGiu) {
            // Chốt chuyển trạng thái duy nhất (R-03, BR-08): chỉ phiên giữ hàng ACTIVE mới được hoàn trả tồn!
            if (!"ACTIVE".equals(phienGiu.layTrangThai())) {
                continue;
            }
            ThucTheTonKhoChienDich tonKho = khoTonKho.timTheoMaMucChienDichDeCapNhat(phienGiu.layMaMucChienDich())
                    .orElse(null);
            if (tonKho != null) {
                int soLuongNha = Math.min(tonKho.layDangGiu(), phienGiu.laySoLuong());
                tonKho.datDangGiu(tonKho.layDangGiu() - soLuongNha);
                tonKho.datTonKhaDung(tonKho.layTonKhaDung() + soLuongNha);
                tonKho.datThoiDiemCapNhat(hienTai);
                danhSachCapNhat.add(chuyenSangDuLieuTonKho(khoTonKho.save(tonKho)));
            }
            phienGiu.datTrangThai(trangThaiDich);
            phienGiu.datGiaiPhongLuc(hienTai);
            khoGiuHang.save(phienGiu);
        }
        if (!danhSachCapNhat.isEmpty()) {
            dichVuBoDem.xoaSauKhiCamKet("products:", "campaigns:");
        }
        return danhSachCapNhat;
    }

    @Override
    public Optional<DuLieuTonKho> timTheoMaMucChienDich(Long maMucChienDich) {
        return khoTonKho.findByMaMucChienDich(maMucChienDich).map(this::chuyenSangDuLieuTonKho);
    }

    @Override
    public Map<Long, DuLieuTonKho> timTheoDanhSachMaMucDangBanDo(Collection<Long> danhSachMaMuc) {
        if (danhSachMaMuc == null || danhSachMaMuc.isEmpty()) return Map.of();
        return khoTonKho.findByMaMucChienDichIn(danhSachMaMuc).stream()
                .map(this::chuyenSangDuLieuTonKho)
                .collect(Collectors.toMap(DuLieuTonKho::maMucChienDich, Function.identity()));
    }

    @Override
    public List<DuLieuTonKho> layTatCaTonKho() {
        return khoTonKho.findAll().stream().map(this::chuyenSangDuLieuTonKho).toList();
    }

    @Override
    public List<DuLieuGiuHang> timLuotGiuTheoMaDon(Long maDonHang) {
        return khoGiuHang.findByMaDonHangOrderByMaMucChienDichAsc(maDonHang).stream()
                .map(this::chuyenSangDuLieuGiuHang)
                .toList();
    }

    @Override
    public List<DuLieuGiuHang> timLuotGiuTheoYeuCauMua(Long maYeuCauMua) {
        return khoGiuHang.findByMaYeuCauMuaOrderByMaMucChienDichAsc(maYeuCauMua).stream()
                .map(this::chuyenSangDuLieuGiuHang)
                .toList();
    }

    @Override
    public List<DuLieuGiuHang> timLuotGiuTheoNguoiDung(Long maNguoiDung) {
        return khoGiuHang.findByMaNguoiDungOrderByThoiDiemTaoDesc(maNguoiDung).stream()
                .map(this::chuyenSangDuLieuGiuHang)
                .toList();
    }

    @Override
    public List<DuLieuGiuHang> layTatCaLuotGiu(String trangThai) {
        List<ThucTheGiuHang> danhSach = (trangThai != null && !trangThai.isBlank() && !"ALL".equalsIgnoreCase(trangThai))
                ? khoGiuHang.findByTrangThaiOrderByThoiDiemTaoDesc(trangThai.toUpperCase())
                : khoGiuHang.findAllByOrderByThoiDiemTaoDesc();
        return danhSach.stream().map(this::chuyenSangDuLieuGiuHang).toList();
    }

    @Override
    public List<DuLieuGiuHang> timLuotGiuHoatDongQuaHan(Instant hienTai) {
        return khoGiuHang.timLuotGiuHoatDongQuaHan(hienTai).stream()
                .map(this::chuyenSangDuLieuGiuHang)
                .toList();
    }

    @Override
    public int laySoLuongNguoiDungDaMua(Long maNguoiDung, Long maMucChienDich) {
        return khoGiuHang.tongSoLuongDaChiemTheoNguoiDungVaMuc(maNguoiDung, maMucChienDich);
    }

    private DuLieuTonKho chuyenSangDuLieuTonKho(ThucTheTonKhoChienDich thucThe) {
        return new DuLieuTonKho(
                thucThe.layMaTonKho(),
                thucThe.layMaMucChienDich(),
                thucThe.laySoLuongPhanBo(),
                thucThe.layTonKhaDung(),
                thucThe.layDangGiu(),
                thucThe.layDaBan(),
                thucThe.layPhienBan(),
                thucThe.layThoiDiemCapNhat()
        );
    }

    private DuLieuGiuHang chuyenSangDuLieuGiuHang(ThucTheGiuHang thucThe) {
        return new DuLieuGiuHang(
                thucThe.layMaPhienGiu(),
                thucThe.layMaMucChienDich(),
                thucThe.layMaNguoiDung(),
                thucThe.layMaYeuCauMua(),
                thucThe.layMaDonHang(),
                thucThe.laySoLuong(),
                thucThe.layTrangThai(),
                thucThe.layHetHanLuc(),
                thucThe.layGiaiPhongLuc(),
                thucThe.layThoiDiemTao()
        );
    }
}
