package com.efss.thanhtoan.internal.mohinh;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * Thực thể JPA ánh xạ bảng giao dịch thanh toán ({@code payment_transactions}).
 */
@Entity
@Table(name = "payment_transactions", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"provider", "provider_txn_ref"})
})
public class ThucTheGiaoDichThanhToan {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long maGiaoDich;

    @Column(name = "order_id", nullable = false)
    private Long maDonHang;

    @Column(name = "provider", nullable = false, length = 64)
    private String nhaCungCap = "MOCK_PAY";

    @Column(name = "provider_txn_ref", nullable = false, length = 128)
    private String maThamChieuCong;

    @Column(name = "amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal soTien;

    @Column(name = "status", nullable = false, length = 32)
    private String trangThai = "INITIATED";

    @Column(name = "raw_webhook_payload", columnDefinition = "TEXT")
    private String duLieuWebhookTho;

    @Column(name = "created_at", nullable = false)
    private Instant thoiDiemTao = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant thoiDiemCapNhat = Instant.now();

    public Long layMaGiaoDich() { return maGiaoDich; }
    public Long layMaDonHang() { return maDonHang; }
    public void datMaDonHang(Long maDonHang) { this.maDonHang = maDonHang; }
    public String layNhaCungCap() { return nhaCungCap; }
    public void datNhaCungCap(String nhaCungCap) { this.nhaCungCap = nhaCungCap; }
    public String layMaThamChieuCong() { return maThamChieuCong; }
    public void datMaThamChieuCong(String maThamChieuCong) { this.maThamChieuCong = maThamChieuCong; }
    public BigDecimal laySoTien() { return soTien; }
    public void datSoTien(BigDecimal soTien) { this.soTien = soTien; }
    public String layTrangThai() { return trangThai; }
    public void datTrangThai(String trangThai) { this.trangThai = trangThai; }
    public String layDuLieuWebhookTho() { return duLieuWebhookTho; }
    public void datDuLieuWebhookTho(String duLieuWebhookTho) { this.duLieuWebhookTho = duLieuWebhookTho; }
    public Instant layThoiDiemTao() { return thoiDiemTao; }
    public void datThoiDiemTao(Instant thoiDiemTao) { this.thoiDiemTao = thoiDiemTao; }
    public Instant layThoiDiemCapNhat() { return thoiDiemCapNhat; }
    public void datThoiDiemCapNhat(Instant thoiDiemCapNhat) { this.thoiDiemCapNhat = thoiDiemCapNhat; }
}
