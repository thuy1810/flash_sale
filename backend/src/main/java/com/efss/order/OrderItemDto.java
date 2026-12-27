package com.efss.order;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record OrderItemDto(
        Long id,
        Long orderId,
        Long productId,
        Long campaignItemId,
        String skuCode,
        String productName,
        int quantity,
        BigDecimal originalUnitPrice,
        BigDecimal lockedUnitPrice
) {}
