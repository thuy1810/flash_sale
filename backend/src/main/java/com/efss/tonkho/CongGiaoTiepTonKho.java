package com.efss.tonkho;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Cổng giao tiếp công khai (Facade) của mô-đun Tồn kho & Giữ hàng.
 */
public interface CongGiaoTiepTonKho {
    DuLieuTonKho khoiTaoTonKho(Long maMucChienDich, int soLuongPhanBo, int soLuongDaBanBanDau);
    DuLieuTonKho dieuChinhPhanBo(Long maNguoiThucHien, Long maChienDich, Long maMucChienDich, Long maSanPham, int soLuongPhanBoMoi);
    DuLieuTonKho nhapThemKho(Long maNguoiThucHien, Long maChienDich, Long maMucChienDich, Long maSanPham, int soLuongThem);

    DuLieuGiuHang giuHangNguyenTu(
            Long maNguoiDung,
            Long maYeuCauMua,
            Long maMucChienDich,
            Long maSanPham,
            String tenSanPham,
            int soLuong,
            int gioiHanMoiNguoi,
            Instant hetHanLuc
    );

    void ganDonHangChoLuotGiu(Long maYeuCauMua, Long maDonHang);
    List<DuLieuTonKho> xacNhanGiuHangChoDon(Long maDonHang);
    List<DuLieuTonKho> nhaGiuHangChoDon(Long maDonHang, String trangThaiDich);
    List<DuLieuTonKho> nhaGiuHangChoYeuCauMua(Long maYeuCauMua, String trangThaiDich);

    Optional<DuLieuTonKho> timTheoMaMucChienDich(Long maMucChienDich);
    Map<Long, DuLieuTonKho> timTheoDanhSachMaMucDangBanDo(Collection<Long> danhSachMaMuc);
    List<DuLieuTonKho> layTatCaTonKho();
    List<DuLieuGiuHang> timLuotGiuTheoMaDon(Long maDonHang);
    List<DuLieuGiuHang> timLuotGiuTheoYeuCauMua(Long maYeuCauMua);
    List<DuLieuGiuHang> timLuotGiuTheoNguoiDung(Long maNguoiDung);
    List<DuLieuGiuHang> layTatCaLuotGiu(String trangThai);
    List<DuLieuGiuHang> timLuotGiuHoatDongQuaHan(Instant hienTai);
    int laySoLuongNguoiDungDaMua(Long maNguoiDung, Long maMucChienDich);
}
