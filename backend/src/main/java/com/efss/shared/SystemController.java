package com.efss.shared;

import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
public class SystemController {
    private final CaptchaService captchaService;
    private final CacheService cacheService;
    private final OutboxService outboxService;
    private final RateLimitService rateLimitService;
    private final RealtimeEventPublisher realtimePublisher;
    private final CircuitBreakerRegistry circuitBreakerRegistry;

    public SystemController(
            CaptchaService captchaService,
            CacheService cacheService,
            OutboxService outboxService,
            RateLimitService rateLimitService,
            RealtimeEventPublisher realtimePublisher,
            CircuitBreakerRegistry circuitBreakerRegistry
    ) {
        this.captchaService = captchaService;
        this.cacheService = cacheService;
        this.outboxService = outboxService;
        this.rateLimitService = rateLimitService;
        this.realtimePublisher = realtimePublisher;
        this.circuitBreakerRegistry = circuitBreakerRegistry;
    }

    /**
     * BR-01 & NFR-05: Authoritative server clock for <= 1s countdown sync.
     */
    @GetMapping("/api/system/server-time")
    public Map<String, Object> serverTime() {
        Instant now = Instant.now();
        return Map.of(
                "serverTimeIso", now.toString(),
                "epochMillis", now.toEpochMilli()
        );
    }

    /**
     * NFR-08 & QAS-03: Anti-bot CAPTCHA challenge.
     */
    @GetMapping("/api/auth/captcha")
    public Map<String, Object> generateCaptcha() {
        return captchaService.generateChallenge();
    }

    /**
     * Monitoring snapshot for Admin Dashboard & Operations.
     */
    @GetMapping({"/api/admin/monitoring", "/admin/monitoring"})
    @PreAuthorize("hasAnyRole('ADMIN','OPERATIONS','MERCHANDISER','SALES_SUPPORT')")
    public Map<String, Object> monitoring() {
        var cb = circuitBreakerRegistry.circuitBreaker("paymentGateway");
        Map<String, Object> cbInfo = new LinkedHashMap<>();
        cbInfo.put("name", cb.getName());
        cbInfo.put("state", cb.getState().name());
        cbInfo.put("failureRate", cb.getMetrics().getFailureRate());
        cbInfo.put("numberOfFailedCalls", cb.getMetrics().getNumberOfFailedCalls());
        cbInfo.put("numberOfSuccessfulCalls", cb.getMetrics().getNumberOfSuccessfulCalls());

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("serverTime", Instant.now().toString());
        res.put("cache", cacheService.getStats());
        res.put("outbox", outboxService.getStats());
        res.put("rateLimitBlockedCount", rateLimitService.getBlockedCount());
        res.put("realtimeConnectedClients", realtimePublisher.getConnectedClients());
        res.put("paymentCircuitBreaker", cbInfo);
        return res;
    }
}
