package com.efss.purchase.internal.controller;

import com.efss.order.OrderDto;
import com.efss.purchase.internal.dto.PurchaseRequests.*;
import com.efss.purchase.internal.service.PurchaseService;
import com.efss.purchase.internal.worker.ExpirationWorker;
import com.efss.shared.EfssPrincipal;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@RestController
public class PurchaseController {
    private final PurchaseService purchaseService;
    private final ExpirationWorker expirationWorker;

    public PurchaseController(PurchaseService purchaseService, ExpirationWorker expirationWorker) {
        this.purchaseService = purchaseService;
        this.expirationWorker = expirationWorker;
    }

    // ---- Unified EFSS Purchase API (BUY_NOW & CART) ----

    @PostMapping("/api/purchase/buy-now")
    public ResponseEntity<Map<String, Object>> buyNow(
            @AuthenticationPrincipal EfssPrincipal user,
            @Valid @RequestBody CreatePurchaseRequest req
    ) {
        var normalized = new CreatePurchaseRequest(req.items(), req.idempotencyKey(), "BUY_NOW", req.asyncQueue());
        return ResponseEntity.status(201).body(purchaseService.submitPurchase(user.userId(), normalized));
    }

    @PostMapping("/api/purchase/checkout-cart")
    public ResponseEntity<Map<String, Object>> checkoutCart(
            @AuthenticationPrincipal EfssPrincipal user,
            @Valid @RequestBody CreatePurchaseRequest req
    ) {
        var normalized = new CreatePurchaseRequest(req.items(), req.idempotencyKey(), "CART", req.asyncQueue());
        return ResponseEntity.status(201).body(purchaseService.submitPurchase(user.userId(), normalized));
    }

    // ---- Backward-compatible Reservations & Orders API (TC04 - TC11) ----

    @PostMapping({"/api/reservations", "/reservations"})
    public ResponseEntity<Map<String, Object>> createReservation(
            @AuthenticationPrincipal EfssPrincipal user,
            @Valid @RequestBody CreatePurchaseRequest req
    ) {
        return ResponseEntity.status(201).body(purchaseService.submitPurchase(user.userId(), req));
    }

    @GetMapping({"/api/reservations", "/reservations"})
    public List<Map<String, Object>> myReservations(@AuthenticationPrincipal EfssPrincipal user) {
        return purchaseService.getUserReservationsWithOrders(user.userId());
    }

    @GetMapping({"/api/reservations/{id}", "/reservations/{id}"})
    public Map<String, Object> reservationDetail(
            @AuthenticationPrincipal EfssPrincipal user,
            @PathVariable Long id
    ) {
        return purchaseService.getReservationDetail(user.userId(), user.role(), id);
    }

    @PostMapping({"/api/reservations/{id}/cancel", "/reservations/{id}/cancel"})
    public Map<String, Object> cancelReservation(
            @AuthenticationPrincipal EfssPrincipal user,
            @PathVariable Long id
    ) {
        return purchaseService.cancelByReservationId(user, id);
    }

    @PostMapping({"/api/orders", "/orders"})
    public ResponseEntity<OrderDto> createOrder(
            @AuthenticationPrincipal EfssPrincipal user,
            @Valid @RequestBody CreateOrderFromReservationRequest req
    ) {
        return ResponseEntity.status(201).body(
                purchaseService.getOrConfirmOrderFromReservation(user.userId(), req.reservationId())
        );
    }

    @PostMapping({"/api/orders/{id}/cancel", "/orders/{id}/cancel"})
    public OrderDto cancelOrder(
            @AuthenticationPrincipal EfssPrincipal user,
            @PathVariable Long id
    ) {
        return purchaseService.cancelOrder(user, id);
    }

    @PostMapping("/api/admin/operations/sweep-expired")
    @PreAuthorize("hasAnyRole('ADMIN','OPERATIONS')")
    public Map<String, Object> sweepExpiredNow() {
        int swept = expirationWorker.sweepExpiredOrdersNow();
        return Map.of(
                "sweptCount", swept,
                "message", swept > 0
                        ? "Đã thu hồi và hoàn kho " + swept + " đơn quá hạn giữ chỗ 10 phút."
                        : "Không có đơn hàng/phiên giữ chỗ nào quá hạn cần thu hồi.",
                "timestamp", Instant.now().toString()
        );
    }
}
