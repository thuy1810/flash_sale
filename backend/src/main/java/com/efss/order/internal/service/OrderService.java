package com.efss.order.internal.service;

import com.efss.order.OrderDto;
import com.efss.order.OrderFacade;
import com.efss.order.OrderItemDto;
import com.efss.order.internal.model.OrderEntity;
import com.efss.order.internal.model.OrderItemEntity;
import com.efss.order.internal.repository.OrderItemRepository;
import com.efss.order.internal.repository.OrderRepository;
import com.efss.shared.EfssException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class OrderService implements OrderFacade {
    private static final DateTimeFormatter CODE_FMT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss").withZone(ZoneOffset.UTC);

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;

    public OrderService(OrderRepository orderRepository, OrderItemRepository orderItemRepository) {
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
    }

    @Override
    @Transactional
    public OrderDto createOrder(CreateOrderCommand cmd) {
        // Idempotent check by purchaseRequestId (UNIQUE constraint in DB)
        Optional<OrderEntity> existing = orderRepository.findByPurchaseRequestId(cmd.purchaseRequestId());
        if (existing.isPresent()) {
            return toDto(existing.get(), orderItemRepository.findByOrderId(existing.get().getId()));
        }

        BigDecimal totalAmount = BigDecimal.ZERO;
        BigDecimal totalOriginal = BigDecimal.ZERO;
        for (CreateOrderItemInput item : cmd.items()) {
            BigDecimal qty = BigDecimal.valueOf(item.quantity());
            totalAmount = totalAmount.add(item.lockedUnitPrice().multiply(qty));
            totalOriginal = totalOriginal.add(item.originalUnitPrice().multiply(qty));
        }
        BigDecimal discountAmount = totalOriginal.subtract(totalAmount).max(BigDecimal.ZERO);

        OrderEntity order = new OrderEntity();
        order.setOrderCode("EFSS-" + CODE_FMT.format(Instant.now()) + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase());
        order.setUserId(cmd.userId());
        order.setPurchaseRequestId(cmd.purchaseRequestId());
        order.setTotalAmount(totalAmount);
        order.setDiscountAmount(discountAmount);
        order.setStatus("PENDING_PAYMENT");
        order.setPaymentExpiresAt(cmd.paymentExpiresAt());
        order.setCreatedAt(Instant.now());
        order.setUpdatedAt(Instant.now());
        OrderEntity savedOrder = orderRepository.save(order);

        List<OrderItemEntity> savedItems = new ArrayList<>();
        for (CreateOrderItemInput input : cmd.items()) {
            OrderItemEntity oi = new OrderItemEntity();
            oi.setOrderId(savedOrder.getId());
            oi.setProductId(input.productId());
            oi.setCampaignItemId(input.campaignItemId());
            oi.setSkuCode(input.skuCode());
            oi.setProductName(input.productName());
            oi.setQuantity(input.quantity());
            oi.setOriginalUnitPrice(input.originalUnitPrice());
            oi.setLockedUnitPrice(input.lockedUnitPrice()); // BR-02: locked immutable price!
            savedItems.add(orderItemRepository.save(oi));
        }

        return toDto(savedOrder, savedItems);
    }

    @Override
    public Optional<OrderDto> findById(Long id) {
        return orderRepository.findById(id).map(o -> toDto(o, orderItemRepository.findByOrderId(o.getId())));
    }

    @Override
    @Transactional
    public Optional<OrderDto> findByIdForUpdate(Long id) {
        return orderRepository.findByIdForUpdate(id).map(o -> toDto(o, orderItemRepository.findByOrderId(o.getId())));
    }

    @Override
    public Optional<OrderDto> findByPurchaseRequestId(Long purchaseRequestId) {
        return orderRepository.findByPurchaseRequestId(purchaseRequestId)
                .map(o -> toDto(o, orderItemRepository.findByOrderId(o.getId())));
    }

    @Override
    public List<OrderDto> findByUserId(Long userId) {
        return mapOrders(orderRepository.findByUserIdOrderByCreatedAtDesc(userId));
    }

    @Override
    public List<OrderDto> findAll(String status) {
        List<OrderEntity> list = (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status))
                ? orderRepository.findByStatusOrderByCreatedAtDesc(status.toUpperCase())
                : orderRepository.findAllByOrderByCreatedAtDesc();
        return mapOrders(list);
    }

    @Override
    public List<OrderDto> findExpiredPendingOrders(Instant now) {
        return mapOrders(orderRepository.findExpiredPending(now));
    }

    @Override
    @Transactional
    public OrderDto markPaid(Long orderId) {
        OrderEntity order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> EfssException.notFound("Không tìm thấy đơn hàng #" + orderId));
        if ("PAID".equals(order.getStatus())) {
            return toDto(order, orderItemRepository.findByOrderId(order.getId()));
        }
        if (!"PENDING_PAYMENT".equals(order.getStatus())) {
            throw EfssException.badRequest("ORDER_NOT_PAYABLE",
                    "Đơn hàng đang ở trạng thái " + order.getStatus() + ", không thể thanh toán.");
        }
        if (order.getPaymentExpiresAt().isBefore(Instant.now())) {
            throw EfssException.badRequest("ORDER_EXPIRED",
                    "Đơn hàng đã quá thời hạn giữ hàng 10 phút, không thể thanh toán.");
        }
        order.setStatus("PAID");
        order.setPaidAt(Instant.now());
        order.setUpdatedAt(Instant.now());
        return toDto(orderRepository.save(order), orderItemRepository.findByOrderId(order.getId()));
    }

    @Override
    @Transactional
    public OrderDto transitionFromPending(Long orderId, String targetStatus) {
        OrderEntity order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> EfssException.notFound("Không tìm thấy đơn hàng #" + orderId));
        if (!"PENDING_PAYMENT".equals(order.getStatus())) {
            throw EfssException.badRequest("INVALID_ORDER_TRANSITION",
                    "Không thể chuyển đơn hàng ở trạng thái " + order.getStatus() + " sang " + targetStatus);
        }
        order.setStatus(targetStatus);
        order.setUpdatedAt(Instant.now());
        return toDto(orderRepository.save(order), orderItemRepository.findByOrderId(order.getId()));
    }

    private List<OrderDto> mapOrders(List<OrderEntity> orders) {
        if (orders.isEmpty()) return List.of();
        List<Long> ids = orders.stream().map(OrderEntity::getId).toList();
        Map<Long, List<OrderItemEntity>> itemsByOrder = orderItemRepository.findByOrderIdIn(ids).stream()
                .collect(Collectors.groupingBy(OrderItemEntity::getOrderId));
        return orders.stream()
                .map(o -> toDto(o, itemsByOrder.getOrDefault(o.getId(), List.of())))
                .toList();
    }

    private OrderDto toDto(OrderEntity o, List<OrderItemEntity> items) {
        List<OrderItemDto> itemDtos = items.stream()
                .map(i -> new OrderItemDto(
                        i.getId(), i.getOrderId(), i.getProductId(), i.getCampaignItemId(),
                        i.getSkuCode(), i.getProductName(), i.getQuantity(),
                        i.getOriginalUnitPrice(), i.getLockedUnitPrice()
                )).toList();
        return new OrderDto(
                o.getId(), o.getOrderCode(), o.getUserId(), o.getPurchaseRequestId(),
                o.getTotalAmount(), o.getDiscountAmount(), o.getStatus(),
                o.getPaymentExpiresAt(), o.getPaidAt(), o.getCreatedAt(), itemDtos
        );
    }
}
