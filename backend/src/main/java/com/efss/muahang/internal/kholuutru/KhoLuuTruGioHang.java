package com.efss.muahang.internal.kholuutru;

import com.efss.muahang.internal.mohinh.ThucTheGioHang;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

/**
 * Kho lưu trữ JPA cho giỏ hàng người dùng.
 */
public interface KhoLuuTruGioHang extends JpaRepository<ThucTheGioHang, Long> {
    Optional<ThucTheGioHang> findByMaNguoiDung(Long maNguoiDung);
}
