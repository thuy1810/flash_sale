package com.efss.payment;

import java.math.BigDecimal;
import java.time.Instant;

public record PaymentTransactionDto(
        Long id,
        Long orderId,
        String provider,
        String providerTxnRef,
        BigDecimal amount,
        String status,
        Instant createdAt
) {}
