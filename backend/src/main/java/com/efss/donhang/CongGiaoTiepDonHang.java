package com.efss.donhang;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Cổng giao tiếp công khai (Facade) của mô-đun Đơn hàng.
 */
public interface CongGiaoTiepDonHang {
    record DauVaoDongDonHang(
            Long maSanPham,
            Long maMucChienDich,
            String maSku,
            String tenSanPham,
            int soLuong,
            BigDecimal donGiaGoc,
            BigDecimal donGiaChot
    ) {}

    record LenhTaoDonHang(
            Long maNguoiDung,
            Long maYeuCauMua,
            Instant hanThanhToan,
            List<DauVaoDongDonHang> danhSachMatHang
    ) {}

    DuLieuDonHang taoDonHang(LenhTaoDonHang lenh);
    Optional<DuLieuDonHang> timTheoMa(Long maDonHang);
    Optional<DuLieuDonHang> timTheoMaDeCapNhat(Long maDonHang);
    Optional<DuLieuDonHang> timTheoMaYeuCauMua(Long maYeuCauMua);
    List<DuLieuDonHang> timTheoNguoiDung(Long maNguoiDung);
    List<DuLieuDonHang> layTatCa(String trangThai);
    List<DuLieuDonHang> timDonChoThanhToanQuaHan(Instant hienTai);
    DuLieuDonHang danhDauDaThanhToan(Long maDonHang);
    DuLieuDonHang chuyenTrangThaiTuChoThanhToan(Long maDonHang, String trangThaiDich);
}
