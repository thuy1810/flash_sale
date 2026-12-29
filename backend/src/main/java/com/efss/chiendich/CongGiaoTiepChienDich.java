package com.efss.chiendich;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Cổng giao tiếp công khai (Facade) của mô-đun Chiến dịch Flash Sale.
 */
public interface CongGiaoTiepChienDich {
    List<DuLieuChienDich> layTatCaChienDich();
    Optional<DuLieuChienDich> timChienDichTheoMa(Long maChienDich);
    Optional<ThongTinSanPhamChienDich> timMucTheoMaMucChienDich(Long maMucChienDich);
    Optional<ThongTinSanPhamChienDich> timMucDangMoTheoMaSanPham(Long maSanPham);
    List<ThongTinSanPhamChienDich> layTatCaSanPhamGianHangDangMo();
    List<ThongTinSanPhamChienDich> layDanhSachMucTheoChienDich(Long maChienDich);

    DuLieuChienDich damBaoChienDichMau(String duongDanTinh, String tenChienDich, Instant batDauLuc, Instant ketThucLuc, String trangThai, Long nguoiTao);
    ThongTinSanPhamChienDich damBaoMucChienDichMau(Long maChienDich, Long maSanPham, BigDecimal giaKhuyenMai, int gioiHanMoiNguoi, int soLuongPhanBo, int soLuongDaBanBanDau);
}
