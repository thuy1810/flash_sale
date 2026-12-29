package com.efss.muahang.internal.kholuutru;

import com.efss.muahang.internal.mohinh.ThucTheMucGioHang;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

/**
 * Kho lưu trữ JPA cho các dòng sản phẩm trong giỏ hàng.
 */
public interface KhoLuuTruMucGioHang extends JpaRepository<ThucTheMucGioHang, Long> {
    List<ThucTheMucGioHang> findByMaGioHangOrderByMaMucGioHangAsc(Long maGioHang);
    Optional<ThucTheMucGioHang> findByMaGioHangAndMaMucChienDich(Long maGioHang, Long maMucChienDich);
    void deleteByMaGioHang(Long maGioHang);
}
