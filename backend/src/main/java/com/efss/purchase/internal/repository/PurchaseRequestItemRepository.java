package com.efss.purchase.internal.repository;

import com.efss.purchase.internal.model.PurchaseRequestItemEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface PurchaseRequestItemRepository extends JpaRepository<PurchaseRequestItemEntity, Long> {
    List<PurchaseRequestItemEntity> findByPurchaseRequestId(Long purchaseRequestId);
}
