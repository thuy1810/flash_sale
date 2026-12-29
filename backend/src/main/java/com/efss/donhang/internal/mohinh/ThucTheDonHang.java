package com.efss.donhang.internal.mohinh;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * Thực thể lưu trữ đơn hàng Flash Sale trong bảng orders.
 */
@Entity
@Table(name = "orders")
public class ThucTheDonHang {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long maDonHang;

    @Column(name = "order_code", nullable = false, unique = true, length = 64)
    private String soDonHang;

    @Column(name = "user_id", nullable = false)
    private Long maNguoiDung;

    @Column(name = "purchase_request_id", nullable = false, unique = true)
    private Long maYeuCauMua;

    @Column(name = "total_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal tongThanhToan;

    @Column(name = "discount_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal tongGiamGia = BigDecimal.ZERO;

    @Column(name = "status", nullable = false, length = 32)
    private String trangThai = "PENDING_PAYMENT";

    @Column(name = "payment_expires_at", nullable = false)
    private Instant hanThanhToan;

    @Column(name = "paid_at")
    private Instant thanhToanLuc;

    @Column(name = "created_at", nullable = false)
    private Instant thoiDiemTao = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant thoiDiemCapNhat = Instant.now();

    public Long layMaDonHang() { return maDonHang; }
    public String laySoDonHang() { return soDonHang; }
    public void datSoDonHang(String soDonHang) { this.soDonHang = soDonHang; }
    public Long layMaNguoiDung() { return maNguoiDung; }
    public void datMaNguoiDung(Long maNguoiDung) { this.maNguoiDung = maNguoiDung; }
    public Long layMaYeuCauMua() { return maYeuCauMua; }
    public void datMaYeuCauMua(Long maYeuCauMua) { this.maYeuCauMua = maYeuCauMua; }
    public BigDecimal layTongThanhToan() { return tongThanhToan; }
    public void datTongThanhToan(BigDecimal tongThanhToan) { this.tongThanhToan = tongThanhToan; }
    public BigDecimal layTongGiamGia() { return tongGiamGia; }
    public void datTongGiamGia(BigDecimal tongGiamGia) { this.tongGiamGia = tongGiamGia; }
    public String layTrangThai() { return trangThai; }
    public void datTrangThai(String trangThai) { this.trangThai = trangThai; }
    public Instant layHanThanhToan() { return hanThanhToan; }
    public void datHanThanhToan(Instant hanThanhToan) { this.hanThanhToan = hanThanhToan; }
    public Instant layThanhToanLuc() { return thanhToanLuc; }
    public void datThanhToanLuc(Instant thanhToanLuc) { this.thanhToanLuc = thanhToanLuc; }
    public Instant layThoiDiemTao() { return thoiDiemTao; }
    public void datThoiDiemTao(Instant thoiDiemTao) { this.thoiDiemTao = thoiDiemTao; }
    public Instant layThoiDiemCapNhat() { return thoiDiemCapNhat; }
    public void datThoiDiemCapNhat(Instant thoiDiemCapNhat) { this.thoiDiemCapNhat = thoiDiemCapNhat; }
}
