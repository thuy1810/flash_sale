package com.efss.chiendich.internal.kholuutru;

import com.efss.chiendich.internal.mohinh.ThucTheChienDichFlashSale;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Kho lưu trữ JPA quản lý chiến dịch Flash Sale.
 */
public interface KhoLuuTruChienDichFlashSale extends JpaRepository<ThucTheChienDichFlashSale, Long> {
    Optional<ThucTheChienDichFlashSale> findByDuongDanTinh(String duongDanTinh);
    List<ThucTheChienDichFlashSale> findAllByOrderByBatDauLucDesc();
    List<ThucTheChienDichFlashSale> findByTrangThaiOrderByBatDauLucAsc(String trangThai);
    List<ThucTheChienDichFlashSale> findByTrangThaiAndBatDauLucLessThanEqual(String trangThai, Instant hienTai);
    List<ThucTheChienDichFlashSale> findByTrangThaiAndKetThucLucLessThanEqual(String trangThai, Instant hienTai);
}
