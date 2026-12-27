package com.efss.inventory;

import java.time.Instant;

public record InventoryDto(
        Long id,
        Long campaignItemId,
        int allocatedQty,
        int remainingQty,
        int heldQty,
        int soldQty,
        long version,
        Instant updatedAt
) {}
