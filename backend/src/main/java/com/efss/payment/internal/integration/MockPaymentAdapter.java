package com.efss.payment.internal.integration;

import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Mock Payment Adapter protected by Resilience4j Circuit Breaker (QAS-04, NFR-12, AS-02).
 * Simulates SUCCESS, FAILED, TIMEOUT_ERROR, and global gateway outage without affecting browse/hold flows.
 */
@Component
public class MockPaymentAdapter implements PaymentGatewayPort {
    private static final Logger log = LoggerFactory.getLogger(MockPaymentAdapter.class);
    private final AtomicBoolean forceOutage = new AtomicBoolean(false);
    private final AtomicInteger artificialDelayMs = new AtomicInteger(0);

    @Override
    @CircuitBreaker(name = "paymentGateway", fallbackMethod = "chargeFallback")
    public GatewayChargeResult charge(Long orderId, BigDecimal amount, String idempotencyKey, String simulateMode) {
        int delay = artificialDelayMs.get();
        if (delay > 0) {
            try {
                Thread.sleep(Math.min(delay, 4000));
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
        }

        if (forceOutage.get() || "TIMEOUT_ERROR".equalsIgnoreCase(simulateMode)) {
            log.warn("MockPaymentAdapter: simulated gateway timeout/outage for Order #{}", orderId);
            throw new IllegalStateException("Cổng thanh toán bên thứ ba không phản hồi (Timeout/Outage)");
        }

        if ("FAILED".equalsIgnoreCase(simulateMode)) {
            return new GatewayChargeResult(
                    true, false, false, idempotencyKey,
                    "Ngân hàng/Ví điện tử từ chối giao dịch (Số dư không đủ hoặc thẻ bị từ chối)"
            );
        }

        return new GatewayChargeResult(
                true, true, false, idempotencyKey,
                "Cổng thanh toán xác nhận giao dịch thành công"
        );
    }

    @SuppressWarnings("unused")
    public GatewayChargeResult chargeFallback(Long orderId, BigDecimal amount, String idempotencyKey, String simulateMode, Throwable ex) {
        boolean isOpen = ex instanceof CallNotPermittedException;
        log.warn("Payment CircuitBreaker fallback triggered for Order #{} (circuitOpen={}): {}",
                orderId, isOpen, ex.getMessage());
        return new GatewayChargeResult(
                false, false, isOpen, idempotencyKey,
                isOpen
                        ? "Cổng thanh toán đang tạm ngắt mạch bảo vệ (Circuit Breaker OPEN). Đơn hàng vẫn được giữ trong 10 phút để bạn thử lại!"
                        : "Cổng thanh toán tạm thời gián đoạn. Đơn hàng vẫn được giữ ở trạng thái Chờ thanh toán trong hạn 10 phút."
        );
    }

    @Override
    public void configureMock(boolean outage, int delayMs) {
        forceOutage.set(outage);
        artificialDelayMs.set(Math.max(0, delayMs));
    }

    @Override
    public boolean isOutageSimulated() {
        return forceOutage.get();
    }

    @Override
    public int getArtificialDelayMs() {
        return artificialDelayMs.get();
    }
}
