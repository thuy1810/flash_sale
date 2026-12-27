package com.efss.order.internal.repository;

import com.efss.order.internal.model.OrderEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<OrderEntity, Long> {
    Optional<OrderEntity> findByPurchaseRequestId(Long purchaseRequestId);
    List<OrderEntity> findByUserIdOrderByCreatedAtDesc(Long userId);
    List<OrderEntity> findByStatusOrderByCreatedAtDesc(String status);
    List<OrderEntity> findAllByOrderByCreatedAtDesc();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM OrderEntity o WHERE o.id = :id")
    Optional<OrderEntity> findByIdForUpdate(Long id);

    @Query("SELECT o FROM OrderEntity o WHERE o.status = 'PENDING_PAYMENT' AND o.paymentExpiresAt < :now ORDER BY o.paymentExpiresAt ASC")
    List<OrderEntity> findExpiredPending(Instant now);
}
