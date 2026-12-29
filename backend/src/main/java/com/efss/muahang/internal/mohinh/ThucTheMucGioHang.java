package com.efss.muahang.internal.mohinh;

import jakarta.persistence.*;

/**
 * Thực thể từng dòng sản phẩm chiến dịch nằm trong giỏ hàng (bảng cart_items).
 */
@Entity
@Table(name = "cart_items", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"cart_id", "campaign_item_id"})
})
public class ThucTheMucGioHang {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long maMucGioHang;

    @Column(name = "cart_id", nullable = false)
    private Long maGioHang;

    @Column(name = "product_id", nullable = false)
    private Long maSanPham;

    @Column(name = "campaign_item_id", nullable = false)
    private Long maMucChienDich;

    @Column(name = "quantity", nullable = false)
    private int soLuong;

    public Long layMaMucGioHang() { return maMucGioHang; }
    public Long layMaGioHang() { return maGioHang; }
    public void datMaGioHang(Long maGioHang) { this.maGioHang = maGioHang; }
    public Long layMaSanPham() { return maSanPham; }
    public void datMaSanPham(Long maSanPham) { this.maSanPham = maSanPham; }
    public Long layMaMucChienDich() { return maMucChienDich; }
    public void datMaMucChienDich(Long maMucChienDich) { this.maMucChienDich = maMucChienDich; }
    public int laySoLuong() { return soLuong; }
    public void datSoLuong(int soLuong) { this.soLuong = soLuong; }
}
