package com.efss.chiendich.internal.mohinh;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * Thực thể JPA ánh xạ bảng mặt hàng thuộc chiến dịch Flash Sale ({@code campaign_items}).
 */
@Entity
@Table(name = "campaign_items", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"campaign_id", "product_id"})
})
public class ThucTheMucChienDich {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long maMucChienDich;

    @Column(name = "campaign_id", nullable = false)
    private Long maChienDich;

    @Column(name = "product_id", nullable = false)
    private Long maSanPham;

    @Column(name = "sku_code", nullable = false, length = 64)
    private String maSku;

    @Column(name = "original_price", nullable = false, precision = 14, scale = 2)
    private BigDecimal giaGoc;

    @Column(name = "floor_price", nullable = false, precision = 14, scale = 2)
    private BigDecimal giaSan;

    @Column(name = "discount_type", nullable = false, length = 32)
    private String loaiGiamGia = "FIXED_PRICE";

    @Column(name = "discount_value", nullable = false, precision = 14, scale = 2)
    private BigDecimal giaTriGiam = BigDecimal.ZERO;

    @Column(name = "sale_price", nullable = false, precision = 14, scale = 2)
    private BigDecimal giaKhuyenMai;

    @Column(name = "max_qty_per_user", nullable = false)
    private int gioiHanMoiNguoi = 2;

    @Column(name = "created_at", nullable = false)
    private Instant thoiDiemTao = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant thoiDiemCapNhat = Instant.now();

    public Long layMaMucChienDich() { return maMucChienDich; }
    public Long layMaChienDich() { return maChienDich; }
    public void datMaChienDich(Long maChienDich) { this.maChienDich = maChienDich; }
    public Long layMaSanPham() { return maSanPham; }
    public void datMaSanPham(Long maSanPham) { this.maSanPham = maSanPham; }
    public String layMaSku() { return maSku; }
    public void datMaSku(String maSku) { this.maSku = maSku; }
    public BigDecimal layGiaGoc() { return giaGoc; }
    public void datGiaGoc(BigDecimal giaGoc) { this.giaGoc = giaGoc; }
    public BigDecimal layGiaSan() { return giaSan; }
    public void datGiaSan(BigDecimal giaSan) { this.giaSan = giaSan; }
    public String layLoaiGiamGia() { return loaiGiamGia; }
    public void datLoaiGiamGia(String loaiGiamGia) { this.loaiGiamGia = loaiGiamGia; }
    public BigDecimal layGiaTriGiam() { return giaTriGiam; }
    public void datGiaTriGiam(BigDecimal giaTriGiam) { this.giaTriGiam = giaTriGiam; }
    public BigDecimal layGiaKhuyenMai() { return giaKhuyenMai; }
    public void datGiaKhuyenMai(BigDecimal giaKhuyenMai) { this.giaKhuyenMai = giaKhuyenMai; }
    public int layGioiHanMoiNguoi() { return gioiHanMoiNguoi; }
    public void datGioiHanMoiNguoi(int gioiHanMoiNguoi) { this.gioiHanMoiNguoi = gioiHanMoiNguoi; }
    public Instant layThoiDiemTao() { return thoiDiemTao; }
    public void datThoiDiemTao(Instant thoiDiemTao) { this.thoiDiemTao = thoiDiemTao; }
    public Instant layThoiDiemCapNhat() { return thoiDiemCapNhat; }
    public void datThoiDiemCapNhat(Instant thoiDiemCapNhat) { this.thoiDiemCapNhat = thoiDiemCapNhat; }
}
