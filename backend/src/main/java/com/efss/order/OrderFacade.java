package com.efss.order;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface OrderFacade {
    record CreateOrderItemInput(
            Long productId,
            Long campaignItemId,
            String skuCode,
            String productName,
            int quantity,
            BigDecimal originalUnitPrice,
            BigDecimal lockedUnitPrice
    ) {}

    record CreateOrderCommand(
            Long userId,
            Long purchaseRequestId,
            Instant paymentExpiresAt,
            List<CreateOrderItemInput> items
    ) {}

    OrderDto createOrder(CreateOrderCommand cmd);
    Optional<OrderDto> findById(Long id);
    Optional<OrderDto> findByIdForUpdate(Long id);
    Optional<OrderDto> findByPurchaseRequestId(Long purchaseRequestId);
    List<OrderDto> findByUserId(Long userId);
    List<OrderDto> findAll(String status);
    List<OrderDto> findExpiredPendingOrders(Instant now);
    OrderDto markPaid(Long orderId);
    OrderDto transitionFromPending(Long orderId, String targetStatus);
}
