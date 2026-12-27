package com.efss.purchase.internal.service;

import com.efss.campaign.CampaignFacade;
import com.efss.campaign.CampaignItemView;
import com.efss.inventory.InventoryDto;
import com.efss.inventory.InventoryFacade;
import com.efss.inventory.InventoryHoldDto;
import com.efss.order.OrderDto;
import com.efss.order.OrderFacade;
import com.efss.order.OrderItemDto;
import com.efss.product.ProductFacade;
import com.efss.purchase.PurchaseFacade;
import com.efss.purchase.PurchaseRequestDto;
import com.efss.purchase.internal.dto.PurchaseRequests.*;
import com.efss.purchase.internal.model.*;
import com.efss.purchase.internal.repository.*;
import com.efss.shared.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

@Service
public class PurchaseService implements PurchaseFacade {
    private static final Logger log = LoggerFactory.getLogger(PurchaseService.class);

    private final PurchaseRequestRepository requestRepo;
    private final PurchaseRequestItemRepository requestItemRepo;
    private final CartRepository cartRepo;
    private final CartItemRepository cartItemRepo;
    private final CampaignFacade campaignFacade;
    private final InventoryFacade inventoryFacade;
    private final OrderFacade orderFacade;
    private final ProductFacade productFacade;
    private final AuditLogService auditLogService;
    private final OutboxService outboxService;
    private final RabbitTemplate rabbitTemplate;
    private final boolean rabbitEnabled;
    private final int holdTtlMinutes;
    private final int maxQueueDepth;
    private final AtomicInteger inFlightQueued = new AtomicInteger(0);

    public PurchaseService(
            PurchaseRequestRepository requestRepo,
            PurchaseRequestItemRepository requestItemRepo,
            CartRepository cartRepo,
            CartItemRepository cartItemRepo,
            CampaignFacade campaignFacade,
            InventoryFacade inventoryFacade,
            OrderFacade orderFacade,
            ProductFacade productFacade,
            AuditLogService auditLogService,
            OutboxService outboxService,
            ObjectProvider<RabbitTemplate> rabbitProvider,
            @Value("${efss.rabbitmq.enabled:false}") boolean rabbitEnabled,
            @Value("${efss.reservation.hold-ttl-minutes:10}") int holdTtlMinutes,
            @Value("${efss.rabbitmq.max-queue-depth:2000}") int maxQueueDepth
    ) {
        this.requestRepo = requestRepo;
        this.requestItemRepo = requestItemRepo;
        this.cartRepo = cartRepo;
        this.cartItemRepo = cartItemRepo;
        this.campaignFacade = campaignFacade;
        this.inventoryFacade = inventoryFacade;
        this.orderFacade = orderFacade;
        this.productFacade = productFacade;
        this.auditLogService = auditLogService;
        this.outboxService = outboxService;
        this.rabbitTemplate = rabbitProvider.getIfAvailable();
        this.rabbitEnabled = rabbitEnabled;
        this.holdTtlMinutes = holdTtlMinutes;
        this.maxQueueDepth = maxQueueDepth;
    }

    /**
     * Unified purchase flow for BUY_NOW, CART checkout, and legacy POST /reservations (BR-04, BR-06, BR-07).
     */
    public Map<String, Object> submitPurchase(Long userId, CreatePurchaseRequest req) {
        String idempotencyKey = (req.idempotencyKey() != null && !req.idempotencyKey().isBlank())
                ? req.idempotencyKey().trim()
                : UUID.randomUUID().toString();

        // 0. Fast idempotency check
        Optional<PurchaseRequestEntity> existing = requestRepo.findByUserIdAndIdempotencyKey(userId, idempotencyKey);
        if (existing.isPresent()) {
            return buildPurchaseResponse(existing.get());
        }

        // Bounded queue backpressure (QAS-05 / NFR-15)
        if (Boolean.TRUE.equals(req.asyncQueue()) && inFlightQueued.get() >= maxQueueDepth) {
            throw EfssException.serviceUnavailable("SYSTEM_BUSY",
                    "Hệ thống đang bận do lưu lượng mua tăng đột biến. Vui lòng thử lại sau ít giây.");
        }

        try {
            return executeAtomicPurchase(userId, req, idempotencyKey);
        } catch (DataIntegrityViolationException race) {
            // Concurrent identical idempotencyKey raced -> return winner cleanly instead of HTTP 500
            return requestRepo.findByUserIdAndIdempotencyKey(userId, idempotencyKey)
                    .map(this::buildPurchaseResponse)
                    .orElseThrow(() -> race);
        }
    }

    @Transactional
    public Map<String, Object> executeAtomicPurchase(Long userId, CreatePurchaseRequest req, String idempotencyKey) {
        Optional<PurchaseRequestEntity> existing = requestRepo.findByUserIdAndIdempotencyKey(userId, idempotencyKey);
        if (existing.isPresent()) {
            return buildPurchaseResponse(existing.get());
        }

        Instant now = Instant.now();
        Instant expiresAt = now.plus(holdTtlMinutes, ChronoUnit.MINUTES);

        // 1. Resolve & merge items, then sort by campaignItemId ASC to eliminate deadlocks!
        Map<Long, Integer> qtyByCampaignItem = new TreeMap<>();
        Map<Long, CampaignItemView> viewByCampaignItem = new HashMap<>();

        for (PurchaseItemInput input : req.items()) {
            CampaignItemView itemView = resolveCampaignItem(input);
            // BR-01: Campaign must be ACTIVE right now according to server clock
            if (!"ACTIVE".equals(itemView.campaignStatus())
                    || (itemView.campaignStartAt() != null && now.isBefore(itemView.campaignStartAt()))
                    || (itemView.campaignEndAt() != null && now.isAfter(itemView.campaignEndAt()))) {
                throw EfssException.badRequest("CAMPAIGN_NOT_ACTIVE",
                        "Sản phẩm '" + itemView.name() + "' hiện không nằm trong khung giờ Flash Sale đang mở bán.");
            }
            qtyByCampaignItem.merge(itemView.campaignItemId(), input.quantity(), Integer::sum);
            viewByCampaignItem.put(itemView.campaignItemId(), itemView);
        }

        // 2. Create PurchaseRequest record
        String sourceType = (req.sourceType() != null && !req.sourceType().isBlank())
                ? req.sourceType().trim().toUpperCase() : "BUY_NOW";
        PurchaseRequestEntity pr = new PurchaseRequestEntity();
        pr.setUserId(userId);
        pr.setIdempotencyKey(idempotencyKey);
        pr.setSourceType(sourceType);
        pr.setStatus("PROCESSING");
        pr.setCreatedAt(now);
        PurchaseRequestEntity savedPr = requestRepo.save(pr);

        List<OrderFacade.CreateOrderItemInput> orderItemInputs = new ArrayList<>();

        // 3. Reserve each item atomically in deterministic sorted order (FOR UPDATE + BR-05 + BR-03)
        for (Map.Entry<Long, Integer> entry : qtyByCampaignItem.entrySet()) {
            Long ciId = entry.getKey();
            int qty = entry.getValue();
            CampaignItemView view = viewByCampaignItem.get(ciId);

            PurchaseRequestItemEntity pri = new PurchaseRequestItemEntity();
            pri.setPurchaseRequestId(savedPr.getId());
            pri.setCampaignItemId(ciId);
            pri.setRequestedQty(qty);
            requestItemRepo.save(pri);

            inventoryFacade.reserveAtomic(
                    userId,
                    savedPr.getId(),
                    ciId,
                    view.id(),
                    view.name(),
                    qty,
                    view.maxQtyPerUser(),
                    expiresAt
            );

            // BR-02: Server locks authoritative salePrice into order_items
            orderItemInputs.add(new OrderFacade.CreateOrderItemInput(
                    view.id(),
                    ciId,
                    view.skuCode(),
                    view.name(),
                    qty,
                    view.originalPrice(),
                    view.price()
            ));
        }

        // 4. Create Order (PENDING_PAYMENT, 10-minute hold TTL) in the SAME ACID transaction (BR-07)
        OrderDto order = orderFacade.createOrder(new OrderFacade.CreateOrderCommand(
                userId,
                savedPr.getId(),
                expiresAt,
                orderItemInputs
        ));

        // 5. Link holds -> order & mark PurchaseRequest SUCCEEDED
        inventoryFacade.attachOrderToHolds(savedPr.getId(), order.id());
        savedPr.setOrderId(order.id());
        savedPr.setStatus("SUCCEEDED");
        savedPr.setProcessedAt(Instant.now());
        requestRepo.save(savedPr);

        // 6. Clear server-side cart if checkout came from CART
        if ("CART".equals(sourceType)) {
            cartRepo.findByUserId(userId).ifPresent(cart -> cartItemRepo.deleteByCartId(cart.getId()));
        }

        // 7. Audit Log & Outbox events
        auditLogService.record(userId, null, "CREATE_RESERVATION", "Order", String.valueOf(order.id()),
                null, Map.of("purchaseRequestId", savedPr.getId(), "orderCode", order.orderCode(), "totalAmount", order.totalAmount(), "idempotencyKey", idempotencyKey),
                "Giữ hàng 10 phút và khởi tạo đơn " + order.orderCode() + " (ACID + FOR UPDATE)");

        outboxService.enqueue("Purchase", String.valueOf(savedPr.getId()), "reservation_created", Map.of(
                "reservationId", savedPr.getId(),
                "orderId", order.id(),
                "userId", userId
        ));
        outboxService.enqueue("Order", String.valueOf(order.id()), "order_created", Map.of(
                "orderId", order.id(),
                "orderCode", order.orderCode(),
                "userId", userId,
                "totalAmount", order.totalAmount()
        ));

        if (rabbitEnabled && rabbitTemplate != null) {
            try {
                rabbitTemplate.convertAndSend(RabbitMqConfig.EFSS_EXCHANGE, "purchase.request",
                        "{\"purchaseRequestId\":" + savedPr.getId() + ",\"orderId\":" + order.id() + "}");
            } catch (Exception ignored) {
            }
        }

        return buildPurchaseResponse(savedPr);
    }

    /**
     * Backward-compatible POST /orders (idempotently returns the Order already linked to reservationId).
     */
    @Transactional(readOnly = true)
    public OrderDto getOrConfirmOrderFromReservation(Long userId, Long reservationId) {
        PurchaseRequestEntity pr = requestRepo.findById(reservationId)
                .orElseThrow(() -> EfssException.notFound("Không tìm thấy phiên giữ chỗ #" + reservationId));
        if (!pr.getUserId().equals(userId)) {
            throw EfssException.forbidden("Bạn không có quyền truy cập phiên giữ chỗ này");
        }
        OrderDto order = orderFacade.findByPurchaseRequestId(pr.getId())
                .orElseThrow(() -> EfssException.notFound("Chưa có đơn hàng cho phiên giữ chỗ #" + reservationId));
        if (!"PENDING_PAYMENT".equals(order.status()) && !"PAID".equals(order.status())) {
            throw EfssException.badRequest("Phiên giữ chỗ/đơn hàng đang ở trạng thái " + order.status());
        }
        return order;
    }

    /**
     * Cancel order / reservation & immediately release held stock (BR-08, TC09, TC10, TC11).
     */
    @Transactional
    public OrderDto cancelOrder(EfssPrincipal actor, Long orderId) {
        OrderDto order = orderFacade.findByIdForUpdate(orderId)
                .orElseThrow(() -> EfssException.notFound("Không tìm thấy đơn hàng #" + orderId));

        boolean isPrivileged = actor.role() == Role.ADMIN || actor.role() == Role.OPERATIONS;
        if (!order.userId().equals(actor.userId()) && !isPrivileged) {
            throw EfssException.forbidden("Bạn không có quyền hủy đơn hàng này");
        }
        if (!"PENDING_PAYMENT".equals(order.status())) {
            throw EfssException.badRequest("Không thể hủy đơn hàng ở trạng thái " + order.status());
        }

        OrderDto cancelled = orderFacade.transitionFromPending(orderId, "CANCELLED");
        List<InventoryDto> releasedInvs = inventoryFacade.releaseHoldsForOrder(orderId, "CANCELLED");

        Map<Long, Long> productByCi = order.items().stream()
                .collect(Collectors.toMap(OrderItemDto::campaignItemId, OrderItemDto::productId, (a, b) -> a));

        for (InventoryDto inv : releasedInvs) {
            Long prodId = productByCi.get(inv.campaignItemId());
            if (prodId != null) {
                outboxService.enqueue("Inventory", String.valueOf(inv.id()), "stock_updated", Map.of(
                        "productId", prodId,
                        "campaignItemId", inv.campaignItemId(),
                        "availableStock", inv.remainingQty(),
                        "reservedStock", inv.heldQty(),
                        "soldStock", inv.soldQty()
                ));
            }
        }

        auditLogService.record(actor.userId(), null, "CANCEL_ORDER", "Order", String.valueOf(orderId),
                Map.of("status", "PENDING_PAYMENT"), Map.of("status", "CANCELLED"),
                "Hủy đơn hàng " + order.orderCode() + " và hoàn trả tồn kho ngay lập tức");

        outboxService.enqueue("Order", String.valueOf(orderId), "order_cancelled", Map.of(
                "orderId", orderId,
                "reservationId", order.purchaseRequestId()
        ));
        outboxService.enqueue("Purchase", String.valueOf(order.purchaseRequestId()), "reservation_released", Map.of(
                "reservationId", order.purchaseRequestId(),
                "reason", "cancelled"
        ));

        return cancelled;
    }

    @Transactional
    public Map<String, Object> cancelByReservationId(EfssPrincipal actor, Long reservationId) {
        PurchaseRequestEntity pr = requestRepo.findById(reservationId)
                .orElseThrow(() -> EfssException.notFound("Không tìm thấy phiên giữ chỗ #" + reservationId));
        boolean isPrivileged = actor.role() == Role.ADMIN || actor.role() == Role.OPERATIONS;
        if (!pr.getUserId().equals(actor.userId()) && !isPrivileged) {
            throw EfssException.forbidden("Bạn không có quyền hủy phiên giữ chỗ này");
        }
        OrderDto order = orderFacade.findByPurchaseRequestId(pr.getId())
                .orElseThrow(() -> EfssException.notFound("Không tìm thấy đơn hàng liên kết"));
        OrderDto cancelled = cancelOrder(actor, order.id());
        return Map.of("id", pr.getId(), "status", "CANCELLED", "order", cancelled);
    }

    /**
     * Expire a single overdue PENDING_PAYMENT order in ONE ACID transaction (invoked by ExpirationWorker).
     */
    @Transactional
    public boolean expireOrderAtomically(Long orderId) {
        Optional<OrderDto> lockedOpt = orderFacade.findByIdForUpdate(orderId);
        if (lockedOpt.isEmpty()) return false;
        OrderDto order = lockedOpt.get();
        if (!"PENDING_PAYMENT".equals(order.status()) || !order.paymentExpiresAt().isBefore(Instant.now())) {
            return false;
        }

        orderFacade.transitionFromPending(orderId, "EXPIRED");
        List<InventoryDto> released = inventoryFacade.releaseHoldsForOrder(orderId, "EXPIRED");

        Map<Long, Long> productByCi = order.items().stream()
                .collect(Collectors.toMap(OrderItemDto::campaignItemId, OrderItemDto::productId, (a, b) -> a));

        for (InventoryDto inv : released) {
            Long prodId = productByCi.get(inv.campaignItemId());
            if (prodId != null) {
                outboxService.enqueue("Inventory", String.valueOf(inv.id()), "stock_updated", Map.of(
                        "productId", prodId,
                        "campaignItemId", inv.campaignItemId(),
                        "availableStock", inv.remainingQty(),
                        "reservedStock", inv.heldQty(),
                        "soldStock", inv.soldQty()
                ));
            }
        }

        auditLogService.record(order.userId(), null, "ORDER_EXPIRED", "Order", String.valueOf(orderId),
                Map.of("status", "PENDING_PAYMENT"), Map.of("status", "EXPIRED"),
                "Hết thời hạn giữ hàng 10 phút, tự động hủy đơn và hoàn kho (<= 30s)");

        outboxService.enqueue("Order", String.valueOf(orderId), "order_expired", Map.of(
                "orderId", orderId,
                "reservationId", order.purchaseRequestId()
        ));
        outboxService.enqueue("Purchase", String.valueOf(order.purchaseRequestId()), "reservation_expired", Map.of(
                "reservationId", order.purchaseRequestId()
        ));
        log.info("Expired Order #{} ({}) and restored {} inventory items", orderId, order.orderCode(), released.size());
        return true;
    }

    // ---- Queries for User Reservations & Orders ----

    public List<Map<String, Object>> getUserReservationsWithOrders(Long userId) {
        List<PurchaseRequestEntity> prs = requestRepo.findByUserIdOrderByCreatedAtDesc(userId);
        List<Map<String, Object>> result = new ArrayList<>();
        for (PurchaseRequestEntity pr : prs) {
            result.add(buildPurchaseResponse(pr));
        }
        return result;
    }

    public Map<String, Object> getReservationDetail(Long userId, Role role, Long reservationId) {
        PurchaseRequestEntity pr = requestRepo.findById(reservationId)
                .orElseThrow(() -> EfssException.notFound("Không tìm thấy phiên giữ chỗ #" + reservationId));
        if (!pr.getUserId().equals(userId) && role != Role.ADMIN && role != Role.OPERATIONS) {
            throw EfssException.forbidden("Bạn không có quyền xem phiên giữ chỗ này");
        }
        return buildPurchaseResponse(pr);
    }

    // ---- Server-side Cart Operations (carts, cart_items) ----

    public Map<String, Object> getCart(Long userId) {
        Optional<CartEntity> cartOpt = cartRepo.findByUserId(userId);
        if (cartOpt.isEmpty()) {
            return Map.of("items", List.of(), "itemCount", 0);
        }
        List<CartItemEntity> rawItems = cartItemRepo.findByCartIdOrderByIdAsc(cartOpt.get().getId());
        List<Map<String, Object>> enriched = new ArrayList<>();
        int count = 0;
        for (CartItemEntity ci : rawItems) {
            Optional<CampaignItemView> view = campaignFacade.findItemByCampaignItemId(ci.getCampaignItemId());
            if (view.isPresent()) {
                enriched.add(Map.of(
                        "id", ci.getId(),
                        "quantity", ci.getQuantity(),
                        "product", view.get()
                ));
                count += ci.getQuantity();
            }
        }
        return Map.of("id", cartOpt.get().getId(), "items", enriched, "itemCount", count);
    }

    @Transactional
    public Map<String, Object> addToCart(Long userId, AddCartItemRequest req) {
        // BR-04: Adding to cart does NOT hold stock yet!
        CampaignItemView itemView = resolveCampaignItem(new PurchaseItemInput(req.productId(), req.campaignItemId(), req.quantity()));
        CartEntity cart = cartRepo.findByUserId(userId).orElseGet(() -> {
            CartEntity c = new CartEntity();
            c.setUserId(userId);
            c.setUpdatedAt(Instant.now());
            return cartRepo.save(c);
        });
        CartItemEntity existing = cartItemRepo.findByCartIdAndCampaignItemId(cart.getId(), itemView.campaignItemId()).orElse(null);
        if (existing != null) {
            existing.setQuantity(existing.getQuantity() + req.quantity());
            cartItemRepo.save(existing);
        } else {
            CartItemEntity ci = new CartItemEntity();
            ci.setCartId(cart.getId());
            ci.setProductId(itemView.id());
            ci.setCampaignItemId(itemView.campaignItemId());
            ci.setQuantity(req.quantity());
            cartItemRepo.save(ci);
        }
        cart.setUpdatedAt(Instant.now());
        cartRepo.save(cart);
        return getCart(userId);
    }

    @Transactional
    public Map<String, Object> updateCartItem(Long userId, Long cartItemId, int quantity) {
        CartEntity cart = cartRepo.findByUserId(userId)
                .orElseThrow(() -> EfssException.notFound("Giỏ hàng trống"));
        CartItemEntity item = cartItemRepo.findById(cartItemId)
                .orElseThrow(() -> EfssException.notFound("Không tìm thấy sản phẩm trong giỏ"));
        if (!item.getCartId().equals(cart.getId())) {
            throw EfssException.forbidden("Không có quyền chỉnh sửa giỏ hàng này");
        }
        if (quantity <= 0) {
            cartItemRepo.delete(item);
        } else {
            item.setQuantity(quantity);
            cartItemRepo.save(item);
        }
        return getCart(userId);
    }

    @Transactional
    public Map<String, Object> clearCart(Long userId) {
        cartRepo.findByUserId(userId).ifPresent(c -> cartItemRepo.deleteByCartId(c.getId()));
        return Map.of("items", List.of(), "itemCount", 0);
    }

    // ---- PurchaseFacade (Public Module API) ----

    @Override
    public long countAllRequests() {
        return requestRepo.count();
    }

    @Override
    public long countByStatus(String status) {
        return requestRepo.countByStatus(status);
    }

    @Override
    public List<PurchaseRequestDto> findRecentRequests(int limit) {
        return requestRepo.findByOrderByCreatedAtDesc(PageRequest.of(0, Math.min(limit, 200)))
                .stream()
                .map(pr -> new PurchaseRequestDto(
                        pr.getId(), pr.getUserId(), pr.getIdempotencyKey(), pr.getSourceType(),
                        pr.getStatus(), pr.getFailureReason(), pr.getOrderId(), pr.getProcessedAt(), pr.getCreatedAt()
                )).toList();
    }

    // ---- Helpers ----

    private CampaignItemView resolveCampaignItem(PurchaseItemInput input) {
        if (input.campaignItemId() != null) {
            return campaignFacade.findItemByCampaignItemId(input.campaignItemId())
                    .orElseThrow(() -> EfssException.notFound("Không tìm thấy mặt hàng chiến dịch #" + input.campaignItemId()));
        }
        if (input.productId() != null) {
            return campaignFacade.findActiveItemByProductId(input.productId())
                    .orElseThrow(() -> EfssException.badRequest("PRODUCT_NOT_IN_ACTIVE_CAMPAIGN",
                            "Sản phẩm #" + input.productId() + " hiện không nằm trong chiến dịch Flash Sale đang diễn ra."));
        }
        throw EfssException.badRequest("Thiếu productId hoặc campaignItemId");
    }

    private Map<String, Object> buildPurchaseResponse(PurchaseRequestEntity pr) {
        OrderDto order = orderFacade.findByPurchaseRequestId(pr.getId()).orElse(null);
        List<InventoryHoldDto> holds = inventoryFacade.findHoldsByPurchaseRequestId(pr.getId());
        Instant expiresAt = order != null ? order.paymentExpiresAt()
                : (!holds.isEmpty() ? holds.get(0).expiresAt() : pr.getCreatedAt().plus(holdTtlMinutes, ChronoUnit.MINUTES));

        // Map reservation status cleanly for frontend compatibility
        String reservationStatus;
        if (order == null) {
            reservationStatus = "SUCCEEDED".equals(pr.getStatus()) ? "ACTIVE" : "CANCELLED";
        } else {
            reservationStatus = switch (order.status()) {
                case "PENDING_PAYMENT" -> "ACTIVE";
                case "PAID" -> "COMPLETED";
                case "EXPIRED" -> "EXPIRED";
                default -> "CANCELLED";
            };
        }

        List<Map<String, Object>> items = new ArrayList<>();
        if (order != null) {
            for (OrderItemDto oi : order.items()) {
                Map<String, Object> itemMap = new LinkedHashMap<>();
                itemMap.put("id", oi.id());
                itemMap.put("productId", oi.productId());
                itemMap.put("campaignItemId", oi.campaignItemId());
                itemMap.put("quantity", oi.quantity());
                itemMap.put("lockedUnitPrice", oi.lockedUnitPrice());
                itemMap.put("originalUnitPrice", oi.originalUnitPrice());
                itemMap.put("product", Map.of(
                        "id", oi.productId(),
                        "name", oi.productName(),
                        "skuCode", oi.skuCode(),
                        "price", oi.lockedUnitPrice(),
                        "originalPrice", oi.originalUnitPrice()
                ));
                items.add(itemMap);
            }
        }

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("id", pr.getId());
        res.put("purchaseRequestId", pr.getId());
        res.put("userId", pr.getUserId());
        res.put("idempotencyKey", pr.getIdempotencyKey());
        res.put("sourceType", pr.getSourceType());
        res.put("requestStatus", pr.getStatus());
        res.put("status", reservationStatus);
        res.put("expiresAt", expiresAt);
        res.put("createdAt", pr.getCreatedAt());
        res.put("items", items);
        res.put("order", order);
        return res;
    }
}
