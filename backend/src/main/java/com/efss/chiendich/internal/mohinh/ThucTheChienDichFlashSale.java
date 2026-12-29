package com.efss.chiendich.internal.mohinh;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * Thực thể JPA ánh xạ bảng chiến dịch Flash Sale ({@code flash_sale_campaigns}).
 */
@Entity
@Table(name = "flash_sale_campaigns")
public class ThucTheChienDichFlashSale {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long maChienDich;

    @Column(name = "campaign_name", nullable = false)
    private String tenChienDich;

    @Column(name = "slug", nullable = false, unique = true, length = 160)
    private String duongDanTinh;

    @Column(name = "start_at", nullable = false)
    private Instant batDauLuc;

    @Column(name = "end_at", nullable = false)
    private Instant ketThucLuc;

    @Column(name = "status", nullable = false, length = 32)
    private String trangThai = "UPCOMING";

    @Column(name = "is_combinable", nullable = false)
    private boolean choPhepKetHopUuDai = false;

    @Column(name = "banner_desktop_url", length = 512)
    private String anhBiaMayTinh;

    @Column(name = "banner_mobile_url", length = 512)
    private String anhBiaDiDong;

    @Column(name = "created_by", nullable = false)
    private Long nguoiTao;

    @Column(name = "created_at", nullable = false)
    private Instant thoiDiemTao = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant thoiDiemCapNhat = Instant.now();

    public Long layMaChienDich() { return maChienDich; }
    public String layTenChienDich() { return tenChienDich; }
    public void datTenChienDich(String tenChienDich) { this.tenChienDich = tenChienDich; }
    public String layDuongDanTinh() { return duongDanTinh; }
    public void datDuongDanTinh(String duongDanTinh) { this.duongDanTinh = duongDanTinh; }
    public Instant layBatDauLuc() { return batDauLuc; }
    public void datBatDauLuc(Instant batDauLuc) { this.batDauLuc = batDauLuc; }
    public Instant layKetThucLuc() { return ketThucLuc; }
    public void datKetThucLuc(Instant ketThucLuc) { this.ketThucLuc = ketThucLuc; }
    public String layTrangThai() { return trangThai; }
    public void datTrangThai(String trangThai) { this.trangThai = trangThai; }
    public boolean coChoPhepKetHopUuDai() { return choPhepKetHopUuDai; }
    public void datChoPhepKetHopUuDai(boolean choPhepKetHopUuDai) { this.choPhepKetHopUuDai = choPhepKetHopUuDai; }
    public String layAnhBiaMayTinh() { return anhBiaMayTinh; }
    public void datAnhBiaMayTinh(String anhBiaMayTinh) { this.anhBiaMayTinh = anhBiaMayTinh; }
    public String layAnhBiaDiDong() { return anhBiaDiDong; }
    public void datAnhBiaDiDong(String anhBiaDiDong) { this.anhBiaDiDong = anhBiaDiDong; }
    public Long layNguoiTao() { return nguoiTao; }
    public void datNguoiTao(Long nguoiTao) { this.nguoiTao = nguoiTao; }
    public Instant layThoiDiemTao() { return thoiDiemTao; }
    public void datThoiDiemTao(Instant thoiDiemTao) { this.thoiDiemTao = thoiDiemTao; }
    public Instant layThoiDiemCapNhat() { return thoiDiemCapNhat; }
    public void datThoiDiemCapNhat(Instant thoiDiemCapNhat) { this.thoiDiemCapNhat = thoiDiemCapNhat; }
}
