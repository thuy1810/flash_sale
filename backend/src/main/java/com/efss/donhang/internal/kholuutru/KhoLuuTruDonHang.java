package com.efss.donhang.internal.kholuutru;

import com.efss.donhang.internal.mohinh.ThucTheDonHang;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Kho lưu trữ truy vấn và khóa bi quan (SELECT ... FOR UPDATE) trên bảng đơn hàng (orders).
 */
public interface KhoLuuTruDonHang extends JpaRepository<ThucTheDonHang, Long> {
    Optional<ThucTheDonHang> findByMaYeuCauMua(Long maYeuCauMua);
    List<ThucTheDonHang> findByMaNguoiDungOrderByThoiDiemTaoDesc(Long maNguoiDung);
    List<ThucTheDonHang> findByTrangThaiOrderByThoiDiemTaoDesc(String trangThai);
    List<ThucTheDonHang> findAllByOrderByThoiDiemTaoDesc();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT dh FROM ThucTheDonHang dh WHERE dh.maDonHang = :maDonHang")
    Optional<ThucTheDonHang> timTheoMaDeCapNhat(@Param("maDonHang") Long maDonHang);

    @Query("SELECT dh FROM ThucTheDonHang dh WHERE dh.trangThai = 'PENDING_PAYMENT' AND dh.hanThanhToan < :hienTai ORDER BY dh.hanThanhToan ASC")
    List<ThucTheDonHang> timDonChoThanhToanQuaHan(@Param("hienTai") Instant hienTai);
}
