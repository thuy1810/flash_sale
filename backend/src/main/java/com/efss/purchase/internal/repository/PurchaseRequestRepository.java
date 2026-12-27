package com.efss.purchase.internal.repository;

import com.efss.purchase.internal.model.PurchaseRequestEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface PurchaseRequestRepository extends JpaRepository<PurchaseRequestEntity, Long> {
    Optional<PurchaseRequestEntity> findByUserIdAndIdempotencyKey(Long userId, String idempotencyKey);
    List<PurchaseRequestEntity> findByUserIdOrderByCreatedAtDesc(Long userId);
    List<PurchaseRequestEntity> findByOrderByCreatedAtDesc(Pageable pageable);
    long countByStatus(String status);
}
