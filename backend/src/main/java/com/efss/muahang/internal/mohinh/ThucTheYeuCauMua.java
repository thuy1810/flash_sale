package com.efss.muahang.internal.mohinh;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * Thực thể yêu cầu đặt mua Flash Sale có khóa chống gửi trùng (bảng purchase_requests).
 */
@Entity
@Table(name = "purchase_requests", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"user_id", "idempotency_key"})
})
public class ThucTheYeuCauMua {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long maYeuCauMua;

    @Column(name = "user_id", nullable = false)
    private Long maNguoiDung;

    @Column(name = "idempotency_key", nullable = false, length = 128)
    private String khoaChongTrung;

    @Column(name = "source_type", nullable = false, length = 32)
    private String nguonDatMua = "BUY_NOW";

    @Column(name = "status", nullable = false, length = 32)
    private String trangThai = "PROCESSING";

    @Column(name = "failure_reason", columnDefinition = "TEXT")
    private String lyDoThatBai;

    @Column(name = "order_id")
    private Long maDonHang;

    @Column(name = "processed_at")
    private Instant thoiDiemXuLy;

    @Column(name = "created_at", nullable = false)
    private Instant thoiDiemTao = Instant.now();

    public Long layMaYeuCauMua() { return maYeuCauMua; }
    public Long layMaNguoiDung() { return maNguoiDung; }
    public void datMaNguoiDung(Long maNguoiDung) { this.maNguoiDung = maNguoiDung; }
    public String layKhoaChongTrung() { return khoaChongTrung; }
    public void datKhoaChongTrung(String khoaChongTrung) { this.khoaChongTrung = khoaChongTrung; }
    public String layNguonDatMua() { return nguonDatMua; }
    public void datNguonDatMua(String nguonDatMua) { this.nguonDatMua = nguonDatMua; }
    public String layTrangThai() { return trangThai; }
    public void datTrangThai(String trangThai) { this.trangThai = trangThai; }
    public String layLyDoThatBai() { return lyDoThatBai; }
    public void datLyDoThatBai(String lyDoThatBai) { this.lyDoThatBai = lyDoThatBai; }
    public Long layMaDonHang() { return maDonHang; }
    public void datMaDonHang(Long maDonHang) { this.maDonHang = maDonHang; }
    public Instant layThoiDiemXuLy() { return thoiDiemXuLy; }
    public void datThoiDiemXuLy(Instant thoiDiemXuLy) { this.thoiDiemXuLy = thoiDiemXuLy; }
    public Instant layThoiDiemTao() { return thoiDiemTao; }
    public void datThoiDiemTao(Instant thoiDiemTao) { this.thoiDiemTao = thoiDiemTao; }
}
