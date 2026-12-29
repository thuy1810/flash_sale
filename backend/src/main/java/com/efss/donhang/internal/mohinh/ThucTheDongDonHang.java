package com.efss.donhang.internal.mohinh;

import jakarta.persistence.*;
import java.math.BigDecimal;

/**
 * Thực thể lưu trữ từng dòng mặt hàng chi tiết của đơn hàng (bảng order_items), chốt bất biến đơn giá tại thời điểm mua (BR-02).
 */
@Entity
@Table(name = "order_items")
public class ThucTheDongDonHang {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long maDongDonHang;

    @Column(name = "order_id", nullable = false)
    private Long maDonHang;

    @Column(name = "product_id", nullable = false)
    private Long maSanPham;

    @Column(name = "campaign_item_id", nullable = false)
    private Long maMucChienDich;

    @Column(name = "sku_code", nullable = false, length = 64)
    private String maSku;

    @Column(name = "product_name", nullable = false)
    private String tenSanPham;

    @Column(name = "quantity", nullable = false)
    private int soLuong;

    @Column(name = "original_unit_price", nullable = false, precision = 14, scale = 2)
    private BigDecimal donGiaGoc;

    @Column(name = "locked_unit_price", nullable = false, precision = 14, scale = 2)
    private BigDecimal donGiaChot;

    public Long layMaDongDonHang() { return maDongDonHang; }
    public Long layMaDonHang() { return maDonHang; }
    public void datMaDonHang(Long maDonHang) { this.maDonHang = maDonHang; }
    public Long layMaSanPham() { return maSanPham; }
    public void datMaSanPham(Long maSanPham) { this.maSanPham = maSanPham; }
    public Long layMaMucChienDich() { return maMucChienDich; }
    public void datMaMucChienDich(Long maMucChienDich) { this.maMucChienDich = maMucChienDich; }
    public String layMaSku() { return maSku; }
    public void datMaSku(String maSku) { this.maSku = maSku; }
    public String layTenSanPham() { return tenSanPham; }
    public void datTenSanPham(String tenSanPham) { this.tenSanPham = tenSanPham; }
    public int laySoLuong() { return soLuong; }
    public void datSoLuong(int soLuong) { this.soLuong = soLuong; }
    public BigDecimal layDonGiaGoc() { return donGiaGoc; }
    public void datDonGiaGoc(BigDecimal donGiaGoc) { this.donGiaGoc = donGiaGoc; }
    public BigDecimal layDonGiaChot() { return donGiaChot; }
    public void datDonGiaChot(BigDecimal donGiaChot) { this.donGiaChot = donGiaChot; }
}
