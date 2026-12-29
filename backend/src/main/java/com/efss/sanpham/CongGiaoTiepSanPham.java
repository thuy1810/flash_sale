package com.efss.sanpham;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Cổng giao tiếp công khai (Facade) của mô-đun Sản phẩm.
 */
public interface CongGiaoTiepSanPham {
    Optional<DuLieuSanPham> timTheoMa(Long maSanPham);
    Optional<DuLieuSanPham> timTheoMaSku(String maSku);
    List<DuLieuSanPham> layTatCa();
    List<DuLieuSanPham> timTheoDanhMuc(String danhMuc);
    Map<Long, DuLieuSanPham> layTatCaDangBanDo();
    long demSoSanPham();
    DuLieuSanPham dieuChinhTonKhoGoc(Long maQuanTriVien, Long maSanPham, int soLuongThayDoi);
    DuLieuSanPham damBaoSanPhamMau(
            String maSku, String tenSanPham, String danhMuc, String thuongHieu,
            String maNhaCungCap, String tenNhaCungCap,
            BigDecimal giaGoc, BigDecimal giaSanAnToan, int tonKhoGoc,
            String duongDanAnh, String moTa, Map<String, String> thongSoKyThuat,
            BigDecimal diemDanhGia, int soLuotDanhGia, String nhanHienThi
    );
}
