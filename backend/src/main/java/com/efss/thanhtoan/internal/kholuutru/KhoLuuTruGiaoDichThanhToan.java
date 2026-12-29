package com.efss.thanhtoan.internal.kholuutru;

import com.efss.thanhtoan.internal.mohinh.ThucTheGiaoDichThanhToan;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/**
 * Kho lưu trữ JPA quản lý lịch sử giao dịch qua cổng thanh toán.
 */
public interface KhoLuuTruGiaoDichThanhToan extends JpaRepository<ThucTheGiaoDichThanhToan, Long> {
    Optional<ThucTheGiaoDichThanhToan> findByNhaCungCapAndMaThamChieuCong(String nhaCungCap, String maThamChieuCong);
    List<ThucTheGiaoDichThanhToan> findByMaDonHangOrderByThoiDiemTaoDesc(Long maDonHang);
    List<ThucTheGiaoDichThanhToan> findByOrderByThoiDiemTaoDesc(Pageable phanTrang);
}
