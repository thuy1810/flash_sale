package com.efss.nguoidung.internal.kholuutru;

import com.efss.nguoidung.internal.mohinh.ThucTheNguoiDung;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

/**
 * Kho lưu trữ truy vấn dữ liệu tài khoản người dùng.
 */
public interface KhoLuuTruNguoiDung extends JpaRepository<ThucTheNguoiDung, Long> {
    Optional<ThucTheNguoiDung> findByEmailIgnoreCase(String email);
    boolean existsByEmailIgnoreCase(String email);
}
