package com.efss.nguoidung;

import com.efss.dungchung.VaiTro;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Cổng giao tiếp công khai (Facade) của mô-đun Người dùng.
 */
public interface CongGiaoTiepNguoiDung {
    Optional<DuLieuNguoiDung> timTheoMa(Long maNguoiDung);
    Optional<DuLieuNguoiDung> timTheoEmail(String email);
    Map<Long, DuLieuNguoiDung> layTatCaDangBanDo();
    List<DuLieuNguoiDung> layTatCa();
    long demSoNguoiDung();
    DuLieuNguoiDung damBaoNguoiDungMau(String email, String matKhauTho, String hoTen, VaiTro vaiTro, boolean batXacThucHaiLop);
}
