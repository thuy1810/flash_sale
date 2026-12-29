package com.efss.muahang;

import java.util.List;

/**
 * Cổng giao tiếp công khai (Facade) của mô-đun Mua hàng.
 */
public interface CongGiaoTiepMuaHang {
    long demTatCaYeuCau();
    long demTheoTrangThai(String trangThai);
    List<DuLieuYeuCauMua> layYeuCauGanDay(int gioiHan);
}
