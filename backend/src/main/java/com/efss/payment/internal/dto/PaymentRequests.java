package com.efss.payment.internal.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public final class PaymentRequests {
    private PaymentRequests() {}

    public record PayOrderRequest(
            String paymentIdempotencyKey,
            String provider,
            String simulateMode // SUCCESS | FAILED | TIMEOUT_ERROR | DUPLICATE_WEBHOOK
    ) {}

    public record WebhookCallbackRequest(
            @NotNull Long orderId,
            @NotBlank String provider,
            @NotBlank String providerTxnRef,
            @NotBlank String status, // SUCCEEDED | FAILED
            @NotNull BigDecimal amount
    ) {}

    public record MockGatewayConfigRequest(
            Boolean forceGatewayOutage,
            Integer artificialDelayMs
    ) {}
}
