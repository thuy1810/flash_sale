package com.efss.dungchung;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

/**
 * Kho lưu trữ truy vấn hàng đợi thông điệp Transactional Outbox.
 */
public interface KhoLuuTruTinNhanOutbox extends JpaRepository<ThucTheTinNhanOutbox, Long> {
    List<ThucTheTinNhanOutbox> findByTrangThaiInOrderByThoiDiemTaoAsc(List<String> danhSachTrangThai, Pageable phanTrang);
    long countByTrangThai(String trangThai);
}
