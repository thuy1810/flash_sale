package com.efss.inventory;

import java.time.Instant;

public record InventoryHoldDto(
        Long id,
        Long campaignItemId,
        Long userId,
        Long purchaseRequestId,
        Long orderId,
        int quantity,
        String status,
        Instant expiresAt,
        Instant releasedAt,
        Instant createdAt
) {}
