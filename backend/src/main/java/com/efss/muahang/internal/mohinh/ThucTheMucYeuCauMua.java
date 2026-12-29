package com.efss.muahang.internal.mohinh;

import jakarta.persistence.*;

/**
 * Thực thể chi tiết từng mặt hàng trong yêu cầu đặt mua (bảng purchase_request_items).
 */
@Entity
@Table(name = "purchase_request_items")
public class ThucTheMucYeuCauMua {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long maMucYeuCauMua;

    @Column(name = "purchase_request_id", nullable = false)
    private Long maYeuCauMua;

    @Column(name = "campaign_item_id", nullable = false)
    private Long maMucChienDich;

    @Column(name = "requested_qty", nullable = false)
    private int soLuongYeuCau;

    public Long layMaMucYeuCauMua() { return maMucYeuCauMua; }
    public Long layMaYeuCauMua() { return maYeuCauMua; }
    public void datMaYeuCauMua(Long maYeuCauMua) { this.maYeuCauMua = maYeuCauMua; }
    public Long layMaMucChienDich() { return maMucChienDich; }
    public void datMaMucChienDich(Long maMucChienDich) { this.maMucChienDich = maMucChienDich; }
    public int laySoLuongYeuCau() { return soLuongYeuCau; }
    public void datSoLuongYeuCau(int soLuongYeuCau) { this.soLuongYeuCau = soLuongYeuCau; }
}
