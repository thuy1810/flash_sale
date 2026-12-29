package com.efss.tonkho.internal.kholuutru;

import com.efss.tonkho.internal.mohinh.ThucTheGiuHang;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

/**
 * Kho lưu trữ truy vấn các phiên giữ hàng (inventory_holds) kèm khóa bi quan và thống kê giới hạn mua.
 */
public interface KhoLuuTruGiuHang extends JpaRepository<ThucTheGiuHang, Long> {
    List<ThucTheGiuHang> findByMaDonHangOrderByMaMucChienDichAsc(Long maDonHang);
    List<ThucTheGiuHang> findByMaYeuCauMuaOrderByMaMucChienDichAsc(Long maYeuCauMua);
    List<ThucTheGiuHang> findByMaNguoiDungOrderByThoiDiemTaoDesc(Long maNguoiDung);
    List<ThucTheGiuHang> findByTrangThaiOrderByThoiDiemTaoDesc(String trangThai);
    List<ThucTheGiuHang> findAllByOrderByThoiDiemTaoDesc();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT gh FROM ThucTheGiuHang gh WHERE gh.maDonHang = :maDonHang ORDER BY gh.maMucChienDich ASC")
    List<ThucTheGiuHang> timTheoMaDonHangDeCapNhat(@Param("maDonHang") Long maDonHang);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT gh FROM ThucTheGiuHang gh WHERE gh.maYeuCauMua = :maYeuCauMua ORDER BY gh.maMucChienDich ASC")
    List<ThucTheGiuHang> timTheoMaYeuCauMuaDeCapNhat(@Param("maYeuCauMua") Long maYeuCauMua);

    @Query("SELECT COALESCE(SUM(gh.soLuong), 0) FROM ThucTheGiuHang gh " +
            "WHERE gh.maNguoiDung = :maNguoiDung AND gh.maMucChienDich = :maMucChienDich AND gh.trangThai IN ('ACTIVE', 'CONFIRMED')")
    int tongSoLuongDaChiemTheoNguoiDungVaMuc(
            @Param("maNguoiDung") Long maNguoiDung,
            @Param("maMucChienDich") Long maMucChienDich
    );

    @Query("SELECT gh FROM ThucTheGiuHang gh WHERE gh.trangThai = 'ACTIVE' AND gh.hetHanLuc < :hienTai ORDER BY gh.hetHanLuc ASC")
    List<ThucTheGiuHang> timLuotGiuHoatDongQuaHan(@Param("hienTai") Instant hienTai);
}
