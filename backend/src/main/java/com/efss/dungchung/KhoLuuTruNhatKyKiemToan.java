package com.efss.dungchung;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

/**
 * Kho lưu trữ truy vấn nhật ký kiểm toán thao tác hệ thống.
 */
public interface KhoLuuTruNhatKyKiemToan extends JpaRepository<ThucTheNhatKyKiemToan, Long> {
    List<ThucTheNhatKyKiemToan> findByOrderByThoiDiemTaoDesc(Pageable phanTrang);
    List<ThucTheNhatKyKiemToan> findByHanhDongOrderByThoiDiemTaoDesc(String hanhDong, Pageable phanTrang);
}
