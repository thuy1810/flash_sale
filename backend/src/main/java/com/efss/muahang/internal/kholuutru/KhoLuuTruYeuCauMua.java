package com.efss.muahang.internal.kholuutru;

import com.efss.muahang.internal.mohinh.ThucTheYeuCauMua;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

/**
 * Kho lưu trữ JPA cho các yêu cầu đặt mua Flash Sale.
 */
public interface KhoLuuTruYeuCauMua extends JpaRepository<ThucTheYeuCauMua, Long> {
    Optional<ThucTheYeuCauMua> findByMaNguoiDungAndKhoaChongTrung(Long maNguoiDung, String khoaChongTrung);
    List<ThucTheYeuCauMua> findByMaNguoiDungOrderByThoiDiemTaoDesc(Long maNguoiDung);
    List<ThucTheYeuCauMua> findByOrderByThoiDiemTaoDesc(Pageable phanTrang);
    long countByTrangThai(String trangThai);
}
