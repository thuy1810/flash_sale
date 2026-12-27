package com.efss.inventory.internal.repository;

import com.efss.inventory.internal.model.InventoryHoldEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;

public interface InventoryHoldRepository extends JpaRepository<InventoryHoldEntity, Long> {
    List<InventoryHoldEntity> findByOrderIdOrderByCampaignItemIdAsc(Long orderId);
    List<InventoryHoldEntity> findByPurchaseRequestIdOrderByCampaignItemIdAsc(Long purchaseRequestId);
    List<InventoryHoldEntity> findByUserIdOrderByCreatedAtDesc(Long userId);
    List<InventoryHoldEntity> findByStatusOrderByCreatedAtDesc(String status);
    List<InventoryHoldEntity> findAllByOrderByCreatedAtDesc();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT h FROM InventoryHoldEntity h WHERE h.orderId = :orderId ORDER BY h.campaignItemId ASC")
    List<InventoryHoldEntity> findByOrderIdForUpdate(Long orderId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT h FROM InventoryHoldEntity h WHERE h.purchaseRequestId = :purchaseRequestId ORDER BY h.campaignItemId ASC")
    List<InventoryHoldEntity> findByPurchaseRequestIdForUpdate(Long purchaseRequestId);

    @Query("SELECT COALESCE(SUM(h.quantity), 0) FROM InventoryHoldEntity h " +
            "WHERE h.userId = :userId AND h.campaignItemId = :campaignItemId AND h.status IN ('ACTIVE', 'CONFIRMED')")
    int sumClaimedQuantityByUserAndItem(Long userId, Long campaignItemId);

    @Query("SELECT h FROM InventoryHoldEntity h WHERE h.status = 'ACTIVE' AND h.expiresAt < :now ORDER BY h.expiresAt ASC")
    List<InventoryHoldEntity> findExpiredActive(Instant now);
}
