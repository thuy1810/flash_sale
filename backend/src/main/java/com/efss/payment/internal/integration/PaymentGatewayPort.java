package com.efss.payment.internal.integration;

import java.math.BigDecimal;

/**
 * Adapter Pattern (Section 3.7.2a): decouples EFSS core from third-party payment providers.
 */
public interface PaymentGatewayPort {
    record GatewayChargeResult(
            boolean reachedGateway,
            boolean paymentApproved,
            boolean circuitOpen,
            String providerTxnRef,
            String message
    ) {}

    GatewayChargeResult charge(Long orderId, BigDecimal amount, String idempotencyKey, String simulateMode);
    void configureMock(boolean forceOutage, int artificialDelayMs);
    boolean isOutageSimulated();
    int getArtificialDelayMs();
}
