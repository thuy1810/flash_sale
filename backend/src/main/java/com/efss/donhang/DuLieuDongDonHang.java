package com.efss.donhang;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;

/**
 * Đối tượng truyền dữ liệu (DTO) của một dòng mặt hàng trong đơn hàng.
 */
public record DuLieuDongDonHang(
        @JsonProperty("id") Long maDongDonHang,
        @JsonProperty("orderId") Long maDonHang,
        @JsonProperty("productId") Long maSanPham,
        @JsonProperty("campaignItemId") Long maMucChienDich,
        @JsonProperty("skuCode") String maSku,
        @JsonProperty("productName") String tenSanPham,
        @JsonProperty("quantity") int soLuong,
        @JsonProperty("originalUnitPrice") BigDecimal donGiaGoc,
        @JsonProperty("lockedUnitPrice") BigDecimal donGiaChot
) {}
