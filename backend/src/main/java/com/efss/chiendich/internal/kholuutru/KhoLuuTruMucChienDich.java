package com.efss.chiendich.internal.kholuutru;

import com.efss.chiendich.internal.mohinh.ThucTheMucChienDich;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Kho lưu trữ JPA quản lý các mặt hàng được cấu hình trong chiến dịch Flash Sale.
 */
public interface KhoLuuTruMucChienDich extends JpaRepository<ThucTheMucChienDich, Long> {
    List<ThucTheMucChienDich> findByMaChienDichOrderByMaMucChienDichAsc(Long maChienDich);
    List<ThucTheMucChienDich> findByMaChienDichInOrderByMaMucChienDichAsc(Collection<Long> danhSachMaChienDich);
    Optional<ThucTheMucChienDich> findByMaChienDichAndMaSanPham(Long maChienDich, Long maSanPham);
    List<ThucTheMucChienDich> findByMaSanPham(Long maSanPham);
    long countByMaChienDich(Long maChienDich);
}
