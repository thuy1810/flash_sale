package com.efss.thanhtoan;

import java.util.List;
import java.util.Map;

/**
 * Cổng giao tiếp công khai (Facade) của mô-đun Thanh toán.
 */
public interface CongGiaoTiepThanhToan {
    List<DuLieuGiaoDichThanhToan> timTheoMaDonHang(Long maDonHang);
    List<DuLieuGiaoDichThanhToan> layGanDay(int gioiHan);
    Map<String, Object> layTrangThaiNgatMach();
}
