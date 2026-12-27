package com.efss.purchase;

import java.time.Instant;
import java.util.List;

public record PurchaseRequestDto(
        Long id,
        Long userId,
        String idempotencyKey,
        String sourceType,
        String status,
        String failureReason,
        Long orderId,
        Instant processedAt,
        Instant createdAt
) {}
