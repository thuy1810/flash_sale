package com.efss.tonkho.internal.kholuutru;

import com.efss.tonkho.internal.mohinh.ThucTheTonKhoChienDich;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Kho lưu trữ truy vấn và khóa bi quan (SELECT ... FOR UPDATE) trên bảng tồn kho chiến dịch.
 */
public interface KhoLuuTruTonKhoChienDich extends JpaRepository<ThucTheTonKhoChienDich, Long> {
    Optional<ThucTheTonKhoChienDich> findByMaMucChienDich(Long maMucChienDich);
    List<ThucTheTonKhoChienDich> findByMaMucChienDichIn(Collection<Long> danhSachMaMucChienDich);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT tk FROM ThucTheTonKhoChienDich tk WHERE tk.maMucChienDich = :maMucChienDich")
    Optional<ThucTheTonKhoChienDich> timTheoMaMucChienDichDeCapNhat(@Param("maMucChienDich") Long maMucChienDich);
}
