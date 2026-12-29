package com.efss.donhang.internal.dichvu;

import com.efss.donhang.CongGiaoTiepDonHang;
import com.efss.donhang.DuLieuDonHang;
import com.efss.donhang.DuLieuDongDonHang;
import com.efss.donhang.internal.kholuutru.KhoLuuTruDonHang;
import com.efss.donhang.internal.kholuutru.KhoLuuTruDongDonHang;
import com.efss.donhang.internal.mohinh.ThucTheDonHang;
import com.efss.donhang.internal.mohinh.ThucTheDongDonHang;
import com.efss.dungchung.NgoaiLeEfss;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Dịch vụ nghiệp vụ quản lý vòng đời đơn hàng Flash Sale (tạo đơn lũy đẳng, chốt giá bất biến BR-02, chuyển trạng thái thanh toán).
 */
@Service
public class DichVuDonHang implements CongGiaoTiepDonHang {
    private static final DateTimeFormatter DINH_DANG_MA =
            DateTimeFormatter.ofPattern("yyyyMMddHHmmss").withZone(ZoneOffset.UTC);

    private final KhoLuuTruDonHang khoDonHang;
    private final KhoLuuTruDongDonHang khoDongDonHang;

    public DichVuDonHang(KhoLuuTruDonHang khoDonHang, KhoLuuTruDongDonHang khoDongDonHang) {
        this.khoDonHang = khoDonHang;
        this.khoDongDonHang = khoDongDonHang;
    }

    @Override
    @Transactional
    public DuLieuDonHang taoDonHang(LenhTaoDonHang lenh) {
        // Kiểm tra tính lũy đẳng theo maYeuCauMua (ràng buộc UNIQUE trong CSDL)
        Optional<ThucTheDonHang> donTonTai = khoDonHang.findByMaYeuCauMua(lenh.maYeuCauMua());
        if (donTonTai.isPresent()) {
            return chuyenSangDuLieuDonHang(donTonTai.get(), khoDongDonHang.findByMaDonHang(donTonTai.get().layMaDonHang()));
        }

        BigDecimal tongThanhToan = BigDecimal.ZERO;
        BigDecimal tongGiaGoc = BigDecimal.ZERO;
        for (DauVaoDongDonHang matHang : lenh.danhSachMatHang()) {
            BigDecimal soLuongBd = BigDecimal.valueOf(matHang.soLuong());
            tongThanhToan = tongThanhToan.add(matHang.donGiaChot().multiply(soLuongBd));
            tongGiaGoc = tongGiaGoc.add(matHang.donGiaGoc().multiply(soLuongBd));
        }
        BigDecimal tongGiamGia = tongGiaGoc.subtract(tongThanhToan).max(BigDecimal.ZERO);

        ThucTheDonHang donHang = new ThucTheDonHang();
        donHang.datSoDonHang("EFSS-" + DINH_DANG_MA.format(Instant.now()) + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase());
        donHang.datMaNguoiDung(lenh.maNguoiDung());
        donHang.datMaYeuCauMua(lenh.maYeuCauMua());
        donHang.datTongThanhToan(tongThanhToan);
        donHang.datTongGiamGia(tongGiamGia);
        donHang.datTrangThai("PENDING_PAYMENT");
        donHang.datHanThanhToan(lenh.hanThanhToan());
        donHang.datThoiDiemTao(Instant.now());
        donHang.datThoiDiemCapNhat(Instant.now());
        ThucTheDonHang donHangDaLuu = khoDonHang.save(donHang);

        List<ThucTheDongDonHang> danhSachDongDaLuu = new ArrayList<>();
        for (DauVaoDongDonHang dauVao : lenh.danhSachMatHang()) {
            ThucTheDongDonHang dongDon = new ThucTheDongDonHang();
            dongDon.datMaDonHang(donHangDaLuu.layMaDonHang());
            dongDon.datMaSanPham(dauVao.maSanPham());
            dongDon.datMaMucChienDich(dauVao.maMucChienDich());
            dongDon.datMaSku(dauVao.maSku());
            dongDon.datTenSanPham(dauVao.tenSanPham());
            dongDon.datSoLuong(dauVao.soLuong());
            dongDon.datDonGiaGoc(dauVao.donGiaGoc());
            dongDon.datDonGiaChot(dauVao.donGiaChot()); // BR-02: đơn giá chốt bất biến tại thời điểm tạo đơn
            danhSachDongDaLuu.add(khoDongDonHang.save(dongDon));
        }

        return chuyenSangDuLieuDonHang(donHangDaLuu, danhSachDongDaLuu);
    }

    @Override
    public Optional<DuLieuDonHang> timTheoMa(Long maDonHang) {
        return khoDonHang.findById(maDonHang)
                .map(don -> chuyenSangDuLieuDonHang(don, khoDongDonHang.findByMaDonHang(don.layMaDonHang())));
    }

    @Override
    @Transactional
    public Optional<DuLieuDonHang> timTheoMaDeCapNhat(Long maDonHang) {
        return khoDonHang.timTheoMaDeCapNhat(maDonHang)
                .map(don -> chuyenSangDuLieuDonHang(don, khoDongDonHang.findByMaDonHang(don.layMaDonHang())));
    }

    @Override
    public Optional<DuLieuDonHang> timTheoMaYeuCauMua(Long maYeuCauMua) {
        return khoDonHang.findByMaYeuCauMua(maYeuCauMua)
                .map(don -> chuyenSangDuLieuDonHang(don, khoDongDonHang.findByMaDonHang(don.layMaDonHang())));
    }

    @Override
    public List<DuLieuDonHang> timTheoNguoiDung(Long maNguoiDung) {
        return anhXaDanhSachDonHang(khoDonHang.findByMaNguoiDungOrderByThoiDiemTaoDesc(maNguoiDung));
    }

    @Override
    public List<DuLieuDonHang> layTatCa(String trangThai) {
        List<ThucTheDonHang> danhSach = (trangThai != null && !trangThai.isBlank() && !"ALL".equalsIgnoreCase(trangThai))
                ? khoDonHang.findByTrangThaiOrderByThoiDiemTaoDesc(trangThai.toUpperCase())
                : khoDonHang.findAllByOrderByThoiDiemTaoDesc();
        return anhXaDanhSachDonHang(danhSach);
    }

    @Override
    public List<DuLieuDonHang> timDonChoThanhToanQuaHan(Instant hienTai) {
        return anhXaDanhSachDonHang(khoDonHang.timDonChoThanhToanQuaHan(hienTai));
    }

    @Override
    @Transactional
    public DuLieuDonHang danhDauDaThanhToan(Long maDonHang) {
        ThucTheDonHang donHang = khoDonHang.timTheoMaDeCapNhat(maDonHang)
                .orElseThrow(() -> NgoaiLeEfss.khongTimThay("Không tìm thấy đơn hàng #" + maDonHang));
        if ("PAID".equals(donHang.layTrangThai())) {
            return chuyenSangDuLieuDonHang(donHang, khoDongDonHang.findByMaDonHang(donHang.layMaDonHang()));
        }
        if (!"PENDING_PAYMENT".equals(donHang.layTrangThai())) {
            throw NgoaiLeEfss.yeuCauKhongHopLe("ORDER_NOT_PAYABLE",
                    "Đơn hàng đang ở trạng thái " + donHang.layTrangThai() + ", không thể thanh toán.");
        }
        if (donHang.layHanThanhToan().isBefore(Instant.now())) {
            throw NgoaiLeEfss.yeuCauKhongHopLe("ORDER_EXPIRED",
                    "Đơn hàng đã quá thời hạn giữ hàng 10 phút, không thể thanh toán.");
        }
        donHang.datTrangThai("PAID");
        donHang.datThanhToanLuc(Instant.now());
        donHang.datThoiDiemCapNhat(Instant.now());
        return chuyenSangDuLieuDonHang(khoDonHang.save(donHang), khoDongDonHang.findByMaDonHang(donHang.layMaDonHang()));
    }

    @Override
    @Transactional
    public DuLieuDonHang chuyenTrangThaiTuChoThanhToan(Long maDonHang, String trangThaiDich) {
        ThucTheDonHang donHang = khoDonHang.timTheoMaDeCapNhat(maDonHang)
                .orElseThrow(() -> NgoaiLeEfss.khongTimThay("Không tìm thấy đơn hàng #" + maDonHang));
        if (!"PENDING_PAYMENT".equals(donHang.layTrangThai())) {
            throw NgoaiLeEfss.yeuCauKhongHopLe("INVALID_ORDER_TRANSITION",
                    "Không thể chuyển đơn hàng ở trạng thái " + donHang.layTrangThai() + " sang " + trangThaiDich);
        }
        donHang.datTrangThai(trangThaiDich);
        donHang.datThoiDiemCapNhat(Instant.now());
        return chuyenSangDuLieuDonHang(khoDonHang.save(donHang), khoDongDonHang.findByMaDonHang(donHang.layMaDonHang()));
    }

    private List<DuLieuDonHang> anhXaDanhSachDonHang(List<ThucTheDonHang> danhSachDon) {
        if (danhSachDon.isEmpty()) return List.of();
        List<Long> danhSachMa = danhSachDon.stream().map(ThucTheDonHang::layMaDonHang).toList();
        Map<Long, List<ThucTheDongDonHang>> dongTheoDon = khoDongDonHang.findByMaDonHangIn(danhSachMa).stream()
                .collect(Collectors.groupingBy(ThucTheDongDonHang::layMaDonHang));
        return danhSachDon.stream()
                .map(don -> chuyenSangDuLieuDonHang(don, dongTheoDon.getOrDefault(don.layMaDonHang(), List.of())))
                .toList();
    }

    private DuLieuDonHang chuyenSangDuLieuDonHang(ThucTheDonHang donHang, List<ThucTheDongDonHang> danhSachDong) {
        List<DuLieuDongDonHang> danhSachDuLieuDong = danhSachDong.stream()
                .map(dong -> new DuLieuDongDonHang(
                        dong.layMaDongDonHang(),
                        dong.layMaDonHang(),
                        dong.layMaSanPham(),
                        dong.layMaMucChienDich(),
                        dong.layMaSku(),
                        dong.layTenSanPham(),
                        dong.laySoLuong(),
                        dong.layDonGiaGoc(),
                        dong.layDonGiaChot()
                )).toList();
        return new DuLieuDonHang(
                donHang.layMaDonHang(),
                donHang.laySoDonHang(),
                donHang.layMaNguoiDung(),
                donHang.layMaYeuCauMua(),
                donHang.layTongThanhToan(),
                donHang.layTongGiamGia(),
                donHang.layTrangThai(),
                donHang.layHanThanhToan(),
                donHang.layThanhToanLuc(),
                donHang.layThoiDiemTao(),
                danhSachDuLieuDong
        );
    }
}
