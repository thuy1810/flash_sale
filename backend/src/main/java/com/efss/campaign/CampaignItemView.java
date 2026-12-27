package com.efss.campaign;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

public record CampaignItemView(
        Long id,                  // productId for storefront compatibility
        Long campaignItemId,
        Long campaignId,
        String campaignName,
        String campaignStatus,
        Instant campaignStartAt,
        Instant campaignEndAt,
        String skuCode,
        String name,
        String category,
        String brand,
        String supplierCode,
        String supplierName,
        BigDecimal price,         // salePrice
        BigDecimal originalPrice,
        BigDecimal safetyFloorPrice,
        int maxQtyPerUser,
        String imageUrl,
        String description,
        Map<String, String> specs,
        BigDecimal rating,
        int reviewCount,
        String badge,
        boolean isFlashSale,
        int totalStock,           // allocatedQty
        int availableStock,       // remainingQty
        int reservedStock,        // heldQty
        int soldStock,            // soldQty
        int masterStock,
        Instant createdAt,
        Instant updatedAt
) {}
