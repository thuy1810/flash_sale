package com.efss.payment.internal.repository;

import com.efss.payment.internal.model.PaymentTransactionEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PaymentTransactionRepository extends JpaRepository<PaymentTransactionEntity, Long> {
    Optional<PaymentTransactionEntity> findByProviderAndProviderTxnRef(String provider, String providerTxnRef);
    List<PaymentTransactionEntity> findByOrderIdOrderByCreatedAtDesc(Long orderId);
    List<PaymentTransactionEntity> findByOrderByCreatedAtDesc(Pageable pageable);
}
