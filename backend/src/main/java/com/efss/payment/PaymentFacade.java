package com.efss.payment;

import java.util.List;
import java.util.Map;

public interface PaymentFacade {
    List<PaymentTransactionDto> findByOrderId(Long orderId);
    List<PaymentTransactionDto> findRecent(int limit);
    Map<String, Object> getCircuitBreakerStatus();
}
