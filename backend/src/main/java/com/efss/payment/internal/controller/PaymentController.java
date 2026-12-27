package com.efss.payment.internal.controller;

import com.efss.payment.internal.dto.PaymentRequests.*;
import com.efss.payment.internal.service.PaymentService;
import com.efss.shared.EfssPrincipal;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
public class PaymentController {
    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping({"/api/orders/{id}/pay", "/orders/{id}/pay"})
    public Map<String, Object> payOrder(
            @AuthenticationPrincipal EfssPrincipal user,
            @PathVariable Long id,
            @RequestBody(required = false) PayOrderRequest req
    ) {
        return paymentService.payOrder(user.userId(), id, req);
    }

    @PostMapping("/api/payments/webhook")
    public Map<String, Object> webhook(
            @RequestHeader(value = "X-Payment-Signature", required = false) String signature,
            @Valid @RequestBody WebhookCallbackRequest req
    ) {
        return paymentService.processSignedWebhook(req, signature);
    }

    @GetMapping("/api/payments/circuit-breaker/status")
    @PreAuthorize("hasAnyRole('ADMIN','OPERATIONS','MERCHANDISER','SALES_SUPPORT')")
    public Map<String, Object> circuitStatus() {
        return paymentService.getCircuitBreakerStatus();
    }

    @PostMapping("/api/payments/mock-config")
    @PreAuthorize("hasAnyRole('ADMIN','OPERATIONS')")
    public Map<String, Object> configureMock(@RequestBody MockGatewayConfigRequest req) {
        return paymentService.configureMockGateway(req);
    }
}
