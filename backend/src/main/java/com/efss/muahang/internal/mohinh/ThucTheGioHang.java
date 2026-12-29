package com.efss.muahang.internal.mohinh;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * Thực thể giỏ hàng phía máy chủ của từng khách hàng (bảng carts).
 */
@Entity
@Table(name = "carts")
public class ThucTheGioHang {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long maGioHang;

    @Column(name = "user_id", nullable = false, unique = true)
    private Long maNguoiDung;

    @Column(name = "updated_at", nullable = false)
    private Instant thoiDiemCapNhat = Instant.now();

    public Long layMaGioHang() { return maGioHang; }
    public Long layMaNguoiDung() { return maNguoiDung; }
    public void datMaNguoiDung(Long maNguoiDung) { this.maNguoiDung = maNguoiDung; }
    public Instant layThoiDiemCapNhat() { return thoiDiemCapNhat; }
    public void datThoiDiemCapNhat(Instant thoiDiemCapNhat) { this.thoiDiemCapNhat = thoiDiemCapNhat; }
}
