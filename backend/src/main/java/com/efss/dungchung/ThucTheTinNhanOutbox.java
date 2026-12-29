package com.efss.dungchung;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * Thực thể lưu trữ thông điệp sự kiện theo mẫu Transactional Outbox trong bảng outbox_messages.
 */
@Entity
@Table(name = "outbox_messages")
public class ThucTheTinNhanOutbox {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long maTinNhan;

    @Column(name = "aggregate_type", nullable = false, length = 64)
    private String loaiThucThe;

    @Column(name = "aggregate_id", nullable = false, length = 64)
    private String maThucThe;

    @Column(name = "event_type", nullable = false, length = 64)
    private String loaiSuKien;

    @Column(name = "payload", nullable = false, columnDefinition = "TEXT")
    private String noiDungJson;

    @Column(name = "status", nullable = false, length = 32)
    private String trangThai = "PENDING";

    @Column(name = "retry_count", nullable = false)
    private int soLanThuLai = 0;

    @Column(name = "last_error", columnDefinition = "TEXT")
    private String loiGanNhat;

    @Column(name = "processed_at")
    private Instant thoiDiemXuLy;

    @Column(name = "created_at", nullable = false)
    private Instant thoiDiemTao = Instant.now();

    public Long layMaTinNhan() { return maTinNhan; }
    public String layLoaiThucThe() { return loaiThucThe; }
    public void datLoaiThucThe(String loaiThucThe) { this.loaiThucThe = loaiThucThe; }
    public String layMaThucThe() { return maThucThe; }
    public void datMaThucThe(String maThucThe) { this.maThucThe = maThucThe; }
    public String layLoaiSuKien() { return loaiSuKien; }
    public void datLoaiSuKien(String loaiSuKien) { this.loaiSuKien = loaiSuKien; }
    public String layNoiDungJson() { return noiDungJson; }
    public void datNoiDungJson(String noiDungJson) { this.noiDungJson = noiDungJson; }
    public String layTrangThai() { return trangThai; }
    public void datTrangThai(String trangThai) { this.trangThai = trangThai; }
    public int laySoLanThuLai() { return soLanThuLai; }
    public void datSoLanThuLai(int soLanThuLai) { this.soLanThuLai = soLanThuLai; }
    public String layLoiGanNhat() { return loiGanNhat; }
    public void datLoiGanNhat(String loiGanNhat) { this.loiGanNhat = loiGanNhat; }
    public Instant layThoiDiemXuLy() { return thoiDiemXuLy; }
    public void datThoiDiemXuLy(Instant thoiDiemXuLy) { this.thoiDiemXuLy = thoiDiemXuLy; }
    public Instant layThoiDiemTao() { return thoiDiemTao; }
    public void datThoiDiemTao(Instant thoiDiemTao) { this.thoiDiemTao = thoiDiemTao; }
}
