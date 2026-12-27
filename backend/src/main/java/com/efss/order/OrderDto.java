package com.efss.order;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record OrderDto(
        Long id,
        String orderCode,
        Long userId,
        Long purchaseRequestId,
        BigDecimal totalAmount,
        BigDecimal discountAmount,
        String status,
        Instant paymentExpiresAt,
        Instant paidAt,
        Instant createdAt,
        List<OrderItemDto> items
) {}
