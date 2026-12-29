package com.efss.sanpham.internal.kholuutru;

import com.efss.sanpham.internal.mohinh.ThucTheSanPham;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/**
 * Kho lưu trữ truy vấn và khóa ghi dữ liệu sản phẩm gốc.
 */
public interface KhoLuuTruSanPham extends JpaRepository<ThucTheSanPham, Long> {
    Optional<ThucTheSanPham> findByMaSkuIgnoreCase(String maSku);
    List<ThucTheSanPham> findByMaDanhMucIgnoreCaseAndDangKinhDoanhTrue(String maDanhMuc);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT sp FROM ThucTheSanPham sp WHERE sp.maSanPham = :maSanPham")
    Optional<ThucTheSanPham> timTheoMaDeCapNhat(@Param("maSanPham") Long maSanPham);
}
