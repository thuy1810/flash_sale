package com.efss.dungchung;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * Thực thể lưu trữ nhật ký kiểm toán thao tác (trước - sau) trong bảng campaign_audit_logs.
 */
@Entity
@Table(name = "campaign_audit_logs")
public class ThucTheNhatKyKiemToan {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long maNhatKy;

    @Column(name = "campaign_id")
    private Long maChienDich;

    @Column(name = "user_id")
    private Long maNguoiDung;

    @Column(name = "action", nullable = false, length = 64)
    private String hanhDong;

    @Column(name = "resource_type", length = 64)
    private String loaiTaiNguyen;

    @Column(name = "resource_id", length = 64)
    private String maTaiNguyen;

    @Column(name = "old_data", columnDefinition = "TEXT")
    private String duLieuCu;

    @Column(name = "new_data", columnDefinition = "TEXT")
    private String duLieuMoi;

    @Column(name = "note", columnDefinition = "TEXT")
    private String ghiChu;

    @Column(name = "created_at", nullable = false)
    private Instant thoiDiemTao = Instant.now();

    public Long layMaNhatKy() { return maNhatKy; }
    public Long layMaChienDich() { return maChienDich; }
    public void datMaChienDich(Long maChienDich) { this.maChienDich = maChienDich; }
    public Long layMaNguoiDung() { return maNguoiDung; }
    public void datMaNguoiDung(Long maNguoiDung) { this.maNguoiDung = maNguoiDung; }
    public String layHanhDong() { return hanhDong; }
    public void datHanhDong(String hanhDong) { this.hanhDong = hanhDong; }
    public String layLoaiTaiNguyen() { return loaiTaiNguyen; }
    public void datLoaiTaiNguyen(String loaiTaiNguyen) { this.loaiTaiNguyen = loaiTaiNguyen; }
    public String layMaTaiNguyen() { return maTaiNguyen; }
    public void datMaTaiNguyen(String maTaiNguyen) { this.maTaiNguyen = maTaiNguyen; }
    public String layDuLieuCu() { return duLieuCu; }
    public void datDuLieuCu(String duLieuCu) { this.duLieuCu = duLieuCu; }
    public String layDuLieuMoi() { return duLieuMoi; }
    public void datDuLieuMoi(String duLieuMoi) { this.duLieuMoi = duLieuMoi; }
    public String layGhiChu() { return ghiChu; }
    public void datGhiChu(String ghiChu) { this.ghiChu = ghiChu; }
    public Instant layThoiDiemTao() { return thoiDiemTao; }
    public void datThoiDiemTao(Instant thoiDiemTao) { this.thoiDiemTao = thoiDiemTao; }
}
