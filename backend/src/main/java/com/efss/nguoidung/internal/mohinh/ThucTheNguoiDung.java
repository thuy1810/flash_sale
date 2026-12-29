package com.efss.nguoidung.internal.mohinh;

import com.efss.dungchung.VaiTro;
import jakarta.persistence.*;
import java.time.Instant;

/**
 * Thực thể lưu trữ thông tin tài khoản người dùng trong bảng users.
 */
@Entity
@Table(name = "users")
public class ThucTheNguoiDung {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long maNguoiDung;

    @Column(name = "email", nullable = false, unique = true)
    private String email;

    @Column(name = "password_hash", nullable = false)
    private String matKhauBam;

    @Column(name = "full_name", nullable = false)
    private String hoTen;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 32)
    private VaiTro vaiTro = VaiTro.BUYER;

    @Column(name = "two_factor_enabled", nullable = false)
    private boolean batXacThucHaiLop = false;

    @Column(name = "two_factor_secret", length = 128)
    private String khoaBiMatHaiLop;

    @Column(name = "is_active", nullable = false)
    private boolean dangHoatDong = true;

    @Column(name = "failed_login_attempts", nullable = false)
    private int soLanSaiMatKhau = 0;

    @Column(name = "locked_until")
    private Instant biKhoaDen;

    @Column(name = "created_at", nullable = false)
    private Instant thoiDiemTao = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant thoiDiemCapNhat = Instant.now();

    public Long layMaNguoiDung() { return maNguoiDung; }
    public String layEmail() { return email; }
    public void datEmail(String email) { this.email = email; }
    public String layMatKhauBam() { return matKhauBam; }
    public void datMatKhauBam(String matKhauBam) { this.matKhauBam = matKhauBam; }
    public String layHoTen() { return hoTen; }
    public void datHoTen(String hoTen) { this.hoTen = hoTen; }
    public VaiTro layVaiTro() { return vaiTro; }
    public void datVaiTro(VaiTro vaiTro) { this.vaiTro = vaiTro; }
    public boolean coBatXacThucHaiLop() { return batXacThucHaiLop; }
    public void datBatXacThucHaiLop(boolean batXacThucHaiLop) { this.batXacThucHaiLop = batXacThucHaiLop; }
    public String layKhoaBiMatHaiLop() { return khoaBiMatHaiLop; }
    public void datKhoaBiMatHaiLop(String khoaBiMatHaiLop) { this.khoaBiMatHaiLop = khoaBiMatHaiLop; }
    public boolean dangHoatDong() { return dangHoatDong; }
    public void datDangHoatDong(boolean dangHoatDong) { this.dangHoatDong = dangHoatDong; }
    public int laySoLanSaiMatKhau() { return soLanSaiMatKhau; }
    public void datSoLanSaiMatKhau(int soLanSaiMatKhau) { this.soLanSaiMatKhau = soLanSaiMatKhau; }
    public Instant layBiKhoaDen() { return biKhoaDen; }
    public void datBiKhoaDen(Instant biKhoaDen) { this.biKhoaDen = biKhoaDen; }
    public Instant layThoiDiemTao() { return thoiDiemTao; }
    public void datThoiDiemTao(Instant thoiDiemTao) { this.thoiDiemTao = thoiDiemTao; }
    public Instant layThoiDiemCapNhat() { return thoiDiemCapNhat; }
    public void datThoiDiemCapNhat(Instant thoiDiemCapNhat) { this.thoiDiemCapNhat = thoiDiemCapNhat; }
}
