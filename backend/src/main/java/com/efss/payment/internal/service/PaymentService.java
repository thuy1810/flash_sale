package com.efss.payment.internal.service;

import com.efss.inventory.InventoryDto;
import com.efss.inventory.InventoryFacade;
import com.efss.order.OrderDto;
import com.efss.order.OrderFacade;
import com.efss.order.OrderItemDto;
import com.efss.payment.PaymentFacade;
import com.efss.payment.PaymentTransactionDto;
import com.efss.payment.internal.dto.PaymentRequests.*;
import com.efss.payment.internal.integration.PaymentGatewayPort;
import com.efss.payment.internal.model.PaymentTransactionEntity;
import com.efss.payment.internal.repository.PaymentTransactionRepository;
import com.efss.shared.*;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class PaymentService implements PaymentFacade {
    private final PaymentTransactionRepository txnRepo;
    private final OrderFacade orderFacade;
    private final InventoryFacade inventoryFacade;
    private final PaymentGatewayPort gatewayAdapter;
    private final AuditLogService auditLogService;
    private final OutboxService outboxService;
    private final CircuitBreakerRegistry circuitBreakerRegistry;
    private final String webhookSecret;

    public PaymentService(
            PaymentTransactionRepository txnRepo,
            OrderFacade orderFacade,
            InventoryFacade inventoryFacade,
            PaymentGatewayPort gatewayAdapter,
            AuditLogService auditLogService,
            OutboxService outboxService,
            CircuitBreakerRegistry circuitBreakerRegistry,
            @Value("${efss.payment.webhook-secret}") String webhookSecret
    ) {
        this.txnRepo = txnRepo;
        this.orderFacade = orderFacade;
        this.inventoryFacade = inventoryFacade;
        this.gatewayAdapter = gatewayAdapter;
        this.auditLogService = auditLogService;
        this.outboxService = outboxService;
        this.circuitBreakerRegistry = circuitBreakerRegistry;
        this.webhookSecret = webhookSecret;
    }

    /**
     * Initiates payment via Adapter + Resilience4j Circuit Breaker (QAS-04, NFR-12, BR-06, BR-07).
     */
    public Map<String, Object> payOrder(Long userId, Long orderId, PayOrderRequest req) {
        String provider = (req != null && req.provider() != null && !req.provider().isBlank())
                ? req.provider().trim().toUpperCase() : "MOCK_PAY";
        String txnRef = (req != null && req.paymentIdempotencyKey() != null && !req.paymentIdempotencyKey().isBlank())
                ? req.paymentIdempotencyKey().trim() : "TXN-" + UUID.randomUUID();
        String simulateMode = (req != null && req.simulateMode() != null) ? req.simulateMode().trim().toUpperCase() : "SUCCESS";

        // 1. Check idempotency BEFORE calling external gateway (BR-06, NFR-19)
        Optional<PaymentTransactionEntity> existingTxn = txnRepo.findByProviderAndProviderTxnRef(provider, txnRef);
        if (existingTxn.isPresent()) {
            OrderDto existingOrder = orderFacade.findById(existingTxn.get().getOrderId())
                    .orElseThrow(() -> EfssException.notFound("Không tìm thấy đơn hàng"));
            if (!existingOrder.userId().equals(userId)) {
                throw EfssException.forbidden("Bạn không sở hữu đơn hàng này");
            }
            return buildPayResponse(existingOrder, existingTxn.get(), true, "Yêu cầu thanh toán trùng lặp — trả kết quả đã xử lý (Idempotent)");
        }

        // 2. Pre-validate ownership and status (non-locking read before external call)
        OrderDto preCheck = orderFacade.findById(orderId)
                .orElseThrow(() -> EfssException.notFound("Không tìm thấy đơn hàng #" + orderId));
        if (!preCheck.userId().equals(userId)) {
            throw EfssException.forbidden("Bạn không có quyền thanh toán đơn hàng này");
        }
        if ("PAID".equals(preCheck.status())) {
            return Map.of("id", preCheck.id(), "status", "PAID", "order", preCheck, "idempotentReplay", true);
        }
        if (!"PENDING_PAYMENT".equals(preCheck.status())) {
            throw EfssException.badRequest("Đơn hàng đang ở trạng thái " + preCheck.status() + ", không thể thanh toán.");
        }
        if (preCheck.paymentExpiresAt().isBefore(Instant.now())) {
            throw EfssException.badRequest("Đơn hàng đã quá thời hạn giữ hàng 10 phút, không thể thanh toán.");
        }

        // 3. Call external Payment Gateway through Adapter + Resilience4j Circuit Breaker (OUTSIDE DB lock!)
        PaymentGatewayPort.GatewayChargeResult gatewayResult =
                gatewayAdapter.charge(orderId, preCheck.totalAmount(), txnRef, simulateMode);

        if (!gatewayResult.reachedGateway()) {
            // QAS-04 & BR-07: Gateway down/timeout -> KEEP order in PENDING_PAYMENT within 10-min hold!
            recordTimeoutAttempt(orderId, provider, txnRef + "-ERR-" + System.currentTimeMillis(), preCheck.totalAmount(), gatewayResult.message());
            throw EfssException.serviceUnavailable(
                    gatewayResult.circuitOpen() ? "PAYMENT_CIRCUIT_OPEN" : "PAYMENT_GATEWAY_UNAVAILABLE",
                    gatewayResult.message()
            );
        }

        // 4. Process signed callback result (if DUPLICATE_WEBHOOK, fire webhook twice to demonstrate BR-06 idempotency!)
        String callbackStatus = gatewayResult.paymentApproved() ? "SUCCEEDED" : "FAILED";
        WebhookCallbackRequest webhook = new WebhookCallbackRequest(orderId, provider, txnRef, callbackStatus, preCheck.totalAmount());
        String signature = signWebhook(webhook);
        Map<String, Object> firstResult = processSignedWebhook(webhook, signature);

        if ("DUPLICATE_WEBHOOK".equals(simulateMode)) {
            // Simulate gateway sending duplicate webhook callback -> must be ignored idempotently!
            Map<String, Object> replayResult = processSignedWebhook(webhook, signature);
            Map<String, Object> combined = new LinkedHashMap<>(firstResult);
            combined.put("duplicateWebhookTested", true);
            combined.put("duplicateReplayHandledSafely", Boolean.TRUE.equals(replayResult.get("idempotentReplay")));
            return combined;
        }

        return firstResult;
    }

    /**
     * External Webhook endpoint with HMAC-SHA256 verification & idempotent replay protection (BR-06, NFR-09, R-03).
     */
    @Transactional
    public Map<String, Object> processSignedWebhook(WebhookCallbackRequest req, String providedSignature) {
        String expectedSig = signWebhook(req);
        if (providedSignature == null || !expectedSig.equals(providedSignature)) {
            throw EfssException.forbidden("Chữ ký Webhook thanh toán (HMAC-SHA256) không hợp lệ — từ chối giả mạo!");
        }

        // 1. Idempotency by (provider, providerTxnRef)
        Optional<PaymentTransactionEntity> existing = txnRepo.findByProviderAndProviderTxnRef(req.provider(), req.providerTxnRef());
        if (existing.isPresent()) {
            OrderDto order = orderFacade.findById(existing.get().getOrderId()).orElseThrow();
            return buildPayResponse(order, existing.get(), true, "Webhook trùng lặp đã được bỏ qua an toàn (BR-06)");
        }

        // 2. Lock Order row (FOR UPDATE) to prevent race with ExpirationWorker (R-03)
        OrderDto order = orderFacade.findByIdForUpdate(req.orderId())
                .orElseThrow(() -> EfssException.notFound("Không tìm thấy đơn hàng #" + req.orderId()));

        if (order.totalAmount().compareTo(req.amount()) != 0) {
            throw EfssException.badRequest("Số tiền thanh toán không khớp với tổng tiền đơn hàng đã chốt (BR-02)");
        }

        PaymentTransactionEntity txn = new PaymentTransactionEntity();
        txn.setOrderId(order.id());
        txn.setProvider(req.provider());
        txn.setProviderTxnRef(req.providerTxnRef());
        txn.setAmount(req.amount());
        txn.setRawWebhookPayload("{\"orderId\":" + req.orderId() + ",\"status\":\"" + req.status() + "\",\"amount\":" + req.amount() + "}");
        txn.setCreatedAt(Instant.now());
        txn.setUpdatedAt(Instant.now());

        // 3. Handle late payment arriving AFTER order already expired/cancelled (Table 4.10 item #3)
        if (!"PENDING_PAYMENT".equals(order.status())) {
            if ("PAID".equals(order.status())) {
                txn.setStatus("SUCCEEDED");
                txnRepo.save(txn);
                return buildPayResponse(order, txn, true, "Đơn hàng đã được thanh toán trước đó");
            }
            txn.setStatus("LATE_RECONCILE");
            txnRepo.save(txn);
            auditLogService.record(order.userId(), null, "PAYMENT_LATE_RECONCILE", "Order", String.valueOf(order.id()),
                    Map.of("orderStatus", order.status()), Map.of("providerTxnRef", req.providerTxnRef(), "amount", req.amount()),
                    "Thanh toán đến sau khi đơn đã " + order.status() + " — ghi nhận chờ đối soát hoàn tiền");
            return buildPayResponse(order, txn, false, "Đơn hàng đã hết hạn/hủy trước khi thanh toán tới; giao dịch đã được ghi nhận đối soát.");
        }

        Map<Long, Long> productByCi = order.items().stream()
                .collect(Collectors.toMap(OrderItemDto::campaignItemId, OrderItemDto::productId, (a, b) -> a));

        if ("SUCCEEDED".equalsIgnoreCase(req.status())) {
            // Confirm order & move held -> sold in ONE ACID transaction
            OrderDto paidOrder = orderFacade.markPaid(order.id());
            List<InventoryDto> updatedInvs = inventoryFacade.confirmHoldsForOrder(order.id());
            txn.setStatus("SUCCEEDED");
            PaymentTransactionEntity savedTxn = txnRepo.save(txn);

            for (InventoryDto inv : updatedInvs) {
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
            auditLogService.record(order.userId(), null, "PAY_ORDER", "Order", String.valueOf(order.id()),
                    Map.of("status", "PENDING_PAYMENT"), Map.of("status", "PAID", "providerTxnRef", req.providerTxnRef()),
                    "Thanh toán thành công qua " + req.provider() + ", chuyển tồn kho Đang giữ -> Đã bán");

            outboxService.enqueue("Order", String.valueOf(order.id()), "order_paid", Map.of(
                    "orderId", order.id(),
                    "orderCode", paidOrder.orderCode(),
                    "reservationId", paidOrder.purchaseRequestId()
            ));
            return buildPayResponse(paidOrder, savedTxn, false, "Thanh toán thành công!");
        } else {
            // Payment FAILED -> mark order FAILED & immediately release held -> remaining (BR-08, NFR-21)
            OrderDto failedOrder = orderFacade.transitionFromPending(order.id(), "FAILED");
            List<InventoryDto> releasedInvs = inventoryFacade.releaseHoldsForOrder(order.id(), "RELEASED");
            txn.setStatus("FAILED");
            PaymentTransactionEntity savedTxn = txnRepo.save(txn);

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
            auditLogService.record(order.userId(), null, "PAY_ORDER_FAILED", "Order", String.valueOf(order.id()),
                    Map.of("status", "PENDING_PAYMENT"), Map.of("status", "FAILED", "providerTxnRef", req.providerTxnRef()),
                    "Thanh toán thất bại — đã hoàn trả tồn kho về khả dụng");

            outboxService.enqueue("Order", String.valueOf(order.id()), "order_cancelled", Map.of(
                    "orderId", order.id(),
                    "reservationId", failedOrder.purchaseRequestId()
            ));
            return buildPayResponse(failedOrder, savedTxn, false, "Thanh toán thất bại — tồn kho đã được hoàn trả ngay lập tức.");
        }
    }

    @Transactional
    public void recordTimeoutAttempt(Long orderId, String provider, String txnRef, BigDecimal amount, String message) {
        PaymentTransactionEntity txn = new PaymentTransactionEntity();
        txn.setOrderId(orderId);
        txn.setProvider(provider);
        txn.setProviderTxnRef(txnRef);
        txn.setAmount(amount);
        txn.setStatus("TIMEOUT");
        txn.setRawWebhookPayload("{\"error\":\"" + message.replace("\"", "'") + "\"}");
        txn.setCreatedAt(Instant.now());
        txn.setUpdatedAt(Instant.now());
        txnRepo.save(txn);
    }

    public String signWebhook(WebhookCallbackRequest req) {
        String data = req.orderId() + ":" + req.provider() + ":" + req.providerTxnRef() + ":" + req.status() + ":" + req.amount().stripTrailingZeros().toPlainString();
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(webhookSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return Base64.getEncoder().encodeToString(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("HMAC sign error", e);
        }
    }

    public Map<String, Object> configureMockGateway(MockGatewayConfigRequest req) {
        boolean outage = req.forceGatewayOutage() != null ? req.forceGatewayOutage() : gatewayAdapter.isOutageSimulated();
        int delay = req.artificialDelayMs() != null ? req.artificialDelayMs() : gatewayAdapter.getArtificialDelayMs();
        gatewayAdapter.configureMock(outage, delay);
        return getCircuitBreakerStatus();
    }

    @Override
    public List<PaymentTransactionDto> findByOrderId(Long orderId) {
        return txnRepo.findByOrderIdOrderByCreatedAtDesc(orderId).stream().map(this::toDto).toList();
    }

    @Override
    public List<PaymentTransactionDto> findRecent(int limit) {
        return txnRepo.findByOrderByCreatedAtDesc(PageRequest.of(0, Math.min(limit, 200)))
                .stream().map(this::toDto).toList();
    }

    @Override
    public Map<String, Object> getCircuitBreakerStatus() {
        var cb = circuitBreakerRegistry.circuitBreaker("paymentGateway");
        return Map.of(
                "state", cb.getState().name(),
                "failureRate", cb.getMetrics().getFailureRate(),
                "failedCalls", cb.getMetrics().getNumberOfFailedCalls(),
                "successfulCalls", cb.getMetrics().getNumberOfSuccessfulCalls(),
                "forceGatewayOutage", gatewayAdapter.isOutageSimulated(),
                "artificialDelayMs", gatewayAdapter.getArtificialDelayMs()
        );
    }

    private Map<String, Object> buildPayResponse(OrderDto order, PaymentTransactionEntity txn, boolean idempotentReplay, String message) {
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("id", order.id());
        res.put("orderCode", order.orderCode());
        res.put("reservationId", order.purchaseRequestId());
        res.put("userId", order.userId());
        res.put("totalAmount", order.totalAmount());
        res.put("status", order.status());
        res.put("paymentId", txn.getProviderTxnRef());
        res.put("paidAt", order.paidAt());
        res.put("createdAt", order.createdAt());
        res.put("items", order.items());
        res.put("transaction", toDto(txn));
        res.put("idempotentReplay", idempotentReplay);
        res.put("message", message);
        return res;
    }

    private PaymentTransactionDto toDto(PaymentTransactionEntity e) {
        return new PaymentTransactionDto(e.getId(), e.getOrderId(), e.getProvider(), e.getProviderTxnRef(),
                e.getAmount(), e.getStatus(), e.getCreatedAt());
    }
}
