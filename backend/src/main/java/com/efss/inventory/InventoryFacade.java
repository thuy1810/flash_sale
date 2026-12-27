package com.efss.inventory;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface InventoryFacade {
    InventoryDto initInventory(Long campaignItemId, int allocatedQty, int initialSoldQty);
    InventoryDto adjustAllocation(Long actorId, Long campaignId, Long campaignItemId, Long productId, int newAllocatedQty);
    InventoryDto restock(Long actorId, Long campaignId, Long campaignItemId, Long productId, int addAmount);

    InventoryHoldDto reserveAtomic(
            Long userId,
            Long purchaseRequestId,
            Long campaignItemId,
            Long productId,
            String productName,
            int quantity,
            int maxQtyPerUser,
            Instant expiresAt
    );

    void attachOrderToHolds(Long purchaseRequestId, Long orderId);
    List<InventoryDto> confirmHoldsForOrder(Long orderId);
    List<InventoryDto> releaseHoldsForOrder(Long orderId, String targetStatus);
    List<InventoryDto> releaseHoldsForPurchaseRequest(Long purchaseRequestId, String targetStatus);

    Optional<InventoryDto> findByCampaignItemId(Long campaignItemId);
    Map<Long, InventoryDto> findByCampaignItemIdsAsMap(Collection<Long> campaignItemIds);
    List<InventoryDto> findAllInventories();
    List<InventoryHoldDto> findHoldsByOrderId(Long orderId);
    List<InventoryHoldDto> findHoldsByPurchaseRequestId(Long purchaseRequestId);
    List<InventoryHoldDto> findHoldsByUserId(Long userId);
    List<InventoryHoldDto> findAllHolds(String status);
    List<InventoryHoldDto> findExpiredActiveHolds(Instant now);
    int getUserClaimedQty(Long userId, Long campaignItemId);
}
