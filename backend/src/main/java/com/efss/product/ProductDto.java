package com.efss.product;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

public record ProductDto(
        Long id,
        String skuCode,
        String name,
        String category,
        String brand,
        String supplierCode,
        String supplierName,
        BigDecimal originalPrice,
        BigDecimal safetyFloorPrice,
        int masterStock,
        String imageUrl,
        String description,
        Map<String, String> specs,
        BigDecimal rating,
        int reviewCount,
        String badge,
        boolean isActive,
        Instant createdAt,
        Instant updatedAt
) {}
