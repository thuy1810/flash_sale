package com.efss.thanhtoan.internal.tichhop;

import java.math.BigDecimal;

/**
 * Cổng kết nối thanh toán theo mẫu thiết kế Adapter (Mục 3.7.2a): tách biệt lõi EFSS khỏi nhà cung cấp thanh toán bên thứ ba.
 */
public interface CongKetNoiThanhToan {
    record KetQuaThuTienCong(
            boolean daKetNoiCong,
            boolean thanhToanDuocDuyet,
            boolean ngatMachDangMo,
            String maThamChieuCong,
            String thongDiep
    ) {}

    KetQuaThuTienCong thuTien(Long maDonHang, BigDecimal soTien, String khoaChongTrung, String cheDoGiaLap);
    void cauHinhGiaLap(boolean batGiaLapSuCo, int doTreGiaLapMs);
    boolean dangGiaLapSuCo();
    int layDoTreGiaLapMs();
}
