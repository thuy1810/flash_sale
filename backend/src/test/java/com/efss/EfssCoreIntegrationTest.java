package com.efss;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class EfssCoreIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private String loginBuyer(String email) throws Exception {
        return loginStaffWith2Fa(email);
    }

    private String loginStaffWith2Fa(String email) throws Exception {
        MvcResult step1 = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"password123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requiresTwoFactor").value(true))
                .andReturn();
        JsonNode node = objectMapper.readTree(step1.getResponse().getContentAsString());
        String challenge = node.get("challengeToken").asText();
        String otp = node.get("devOtpHint").asText();

        MvcResult step2 = mockMvc.perform(post("/api/auth/verify-2fa")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"challengeToken\":\"" + challenge + "\",\"otpCode\":\"" + otp + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(step2.getResponse().getContentAsString()).get("accessToken").asText();
    }

    @Test
    void tc13And5RoleRbacEnforcedStrictly() throws Exception {
        String buyerToken = loginBuyer("user@example.com");
        String merchToken = loginStaffWith2Fa("merchandiser@example.com");
        String supportToken = loginStaffWith2Fa("support@example.com");
        String opsToken = loginStaffWith2Fa("ops@example.com");
        String adminToken = loginStaffWith2Fa("admin@example.com");

        // TC12: Unauthenticated -> 401
        mockMvc.perform(get("/admin/dashboard")).andExpect(status().isUnauthorized());

        // TC13: BUYER must be blocked (403) on ALL admin endpoints!
        mockMvc.perform(get("/admin/dashboard").header("Authorization", "Bearer " + buyerToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/users").header("Authorization", "Bearer " + buyerToken))
                .andExpect(status().isForbidden());

        // SALES_SUPPORT: read-only dashboard ok, cannot create campaign (403)
        mockMvc.perform(get("/admin/dashboard").header("Authorization", "Bearer " + supportToken))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/admin/campaigns")
                        .header("Authorization", "Bearer " + supportToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"campaignName\":\"Test\",\"startAt\":\"" + Instant.now().plus(1, ChronoUnit.HOURS) + "\",\"endAt\":\"" + Instant.now().plus(2, ChronoUnit.HOURS) + "\"}"))
                .andExpect(status().isForbidden());

        // MERCHANDISER: cannot access /api/admin/users (403), CAN access reporting summary
        mockMvc.perform(get("/api/admin/users").header("Authorization", "Bearer " + merchToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/reporting/summary").header("Authorization", "Bearer " + merchToken))
                .andExpect(status().isOk());

        // OPERATIONS: CAN reconcile inventory, cannot access /api/admin/users
        mockMvc.perform(get("/api/reporting/reconcile").header("Authorization", "Bearer " + opsToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.healthy").value(true));
        mockMvc.perform(get("/api/admin/users").header("Authorization", "Bearer " + opsToken))
                .andExpect(status().isForbidden());

        // ADMIN: full access including users
        mockMvc.perform(get("/api/admin/users").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
    }

    @Test
    void campaignValidationBlocksInvalidRulesBR01BR02BR03() throws Exception {
        String merchToken = loginStaffWith2Fa("merchandiser@example.com");

        // BR-01: Past start time blocked
        mockMvc.perform(post("/api/admin/campaigns")
                        .header("Authorization", "Bearer " + merchToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"campaignName\":\"Past\",\"startAt\":\"" + Instant.now().minus(2, ChronoUnit.HOURS)
                                + "\",\"endAt\":\"" + Instant.now().plus(1, ChronoUnit.HOURS) + "\"}"))
                .andExpect(status().isBadRequest());

        // Valid upcoming campaign
        MvcResult created = mockMvc.perform(post("/api/admin/campaigns")
                        .header("Authorization", "Bearer " + merchToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"campaignName\":\"Flash Sale Test Valid\",\"startAt\":\"" + Instant.now().plus(2, ChronoUnit.HOURS)
                                + "\",\"endAt\":\"" + Instant.now().plus(4, ChronoUnit.HOURS) + "\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long campaignId = objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asLong();

        // BR-02: salePrice >= originalPrice blocked
        mockMvc.perform(post("/api/admin/campaigns/" + campaignId + "/items")
                        .header("Authorization", "Bearer " + merchToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":2,\"salePrice\":99999999,\"allocatedQty\":5,\"maxQtyPerUser\":2}"))
                .andExpect(status().isBadRequest());

        // Safety floor violation blocked (product #2 floor = 22,000,000)
        mockMvc.perform(post("/api/admin/campaigns/" + campaignId + "/items")
                        .header("Authorization", "Bearer " + merchToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":2,\"salePrice\":5000000,\"allocatedQty\":5,\"maxQtyPerUser\":2}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void fourCoreScenariosIdempotencyPaymentCircuitBreakerAndBR05Limit() throws Exception {
        String buyerToken = loginBuyer("user2@example.com");
        String adminToken = loginStaffWith2Fa("admin@example.com");

        // 1. In-stock purchase + Idempotency (BR-06 / NFR-19)
        String idemKey = "test-idem-" + UUID.randomUUID();
        MvcResult r1 = mockMvc.perform(post("/api/purchase/buy-now")
                        .header("Authorization", "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\":[{\"productId\":2,\"quantity\":2}],\"idempotencyKey\":\"" + idemKey + "\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode j1 = objectMapper.readTree(r1.getResponse().getContentAsString());
        long orderId = j1.get("order").get("id").asLong();

        // Retry with SAME idempotencyKey -> returns exact SAME orderId
        MvcResult r2 = mockMvc.perform(post("/api/purchase/buy-now")
                        .header("Authorization", "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\":[{\"productId\":2,\"quantity\":2}],\"idempotencyKey\":\"" + idemKey + "\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        assertThat(objectMapper.readTree(r2.getResponse().getContentAsString()).get("order").get("id").asLong())
                .isEqualTo(orderId);

        // 2. BR-05: Product #2 has maxQtyPerUser=3; already holds 2 -> requesting 2 more must fail!
        mockMvc.perform(post("/api/purchase/buy-now")
                        .header("Authorization", "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\":[{\"productId\":2,\"quantity\":2}],\"idempotencyKey\":\"" + UUID.randomUUID() + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PURCHASE_LIMIT_EXCEEDED"));

        // 3. QAS-04: Payment Gateway timeout/outage -> 503, Order stays PENDING_PAYMENT, browse still 200 OK!
        mockMvc.perform(post("/api/orders/" + orderId + "/pay")
                        .header("Authorization", "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"paymentIdempotencyKey\":\"pay-err-1\",\"simulateMode\":\"TIMEOUT_ERROR\"}"))
                .andExpect(status().isServiceUnavailable());

        // Browse still works during payment error (NFR-12)
        mockMvc.perform(get("/api/products")).andExpect(status().isOk());

        // 4. Payment FAILED -> releases stock immediately (BR-08)
        mockMvc.perform(post("/api/orders/" + orderId + "/pay")
                        .header("Authorization", "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"paymentIdempotencyKey\":\"pay-fail-1\",\"simulateMode\":\"FAILED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FAILED"));

        // 5. Forged webhook rejected with 403 (NFR-09)
        mockMvc.perform(post("/api/payments/webhook")
                        .header("X-Payment-Signature", "fake-signature")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"orderId\":" + orderId + ",\"provider\":\"MOCK_PAY\",\"providerTxnRef\":\"tx-fake\",\"status\":\"SUCCEEDED\",\"amount\":1000}"))
                .andExpect(status().isForbidden());

        // 6. Duplicate webhook test & successful pay on a fresh order
        MvcResult r3 = mockMvc.perform(post("/api/purchase/buy-now")
                        .header("Authorization", "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\":[{\"productId\":2,\"quantity\":1}],\"idempotencyKey\":\"" + UUID.randomUUID() + "\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long orderId2 = objectMapper.readTree(r3.getResponse().getContentAsString()).get("order").get("id").asLong();

        mockMvc.perform(post("/api/orders/" + orderId2 + "/pay")
                        .header("Authorization", "Bearer " + buyerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"paymentIdempotencyKey\":\"pay-dup-" + UUID.randomUUID() + "\",\"simulateMode\":\"DUPLICATE_WEBHOOK\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID"))
                .andExpect(jsonPath("$.duplicateReplayHandledSafely").value(true));

        // 7. Stock reconciliation invariant diff == 0
        mockMvc.perform(get("/api/reporting/reconcile").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.healthy").value(true))
                .andExpect(jsonPath("$.invariantDiscrepancies").value(0));
    }

    @Test
    void concurrentAntiOversell20RequestsFor6UnitsAgainst100Stock() throws Exception {
        String buyerToken = loginBuyer("user3@example.com");
        String adminToken = loginStaffWith2Fa("admin@example.com");

        int totalRequests = 20;
        ExecutorService pool = Executors.newFixedThreadPool(10);
        CountDownLatch ready = new CountDownLatch(totalRequests);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger succeeded = new AtomicInteger();
        AtomicInteger rejected = new AtomicInteger();

        List<Future<?>> futures = new ArrayList<>();
        for (int i = 0; i < totalRequests; i++) {
            final String key = "conc-" + i + "-" + UUID.randomUUID();
            futures.add(pool.submit(() -> {
                ready.countDown();
                try {
                    start.await();
                    MvcResult res = mockMvc.perform(post("/reservations")
                                    .header("Authorization", "Bearer " + buyerToken)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content("{\"items\":[{\"productId\":1,\"quantity\":6}],\"idempotencyKey\":\"" + key + "\"}"))
                            .andReturn();
                    if (res.getResponse().getStatus() == 201) {
                        succeeded.incrementAndGet();
                    } else {
                        rejected.incrementAndGet();
                    }
                } catch (Exception e) {
                    rejected.incrementAndGet();
                }
            }));
        }

        ready.await(10, TimeUnit.SECONDS);
        start.countDown();
        for (Future<?> f : futures) {
            f.get(30, TimeUnit.SECONDS);
        }
        pool.shutdown();

        // 100 stock / 6 per request = max 16 succeed (96 units), 4 rejected, remaining = 4!
        assertThat(succeeded.get()).isEqualTo(16);
        assertThat(rejected.get()).isEqualTo(4);

        MvcResult p1 = mockMvc.perform(get("/products/1")).andExpect(status().isOk()).andReturn();
        JsonNode p1Node = objectMapper.readTree(p1.getResponse().getContentAsString());
        assertThat(p1Node.get("availableStock").asInt()).isEqualTo(4);
        assertThat(p1Node.get("reservedStock").asInt()).isEqualTo(96);

        // Verify reconciliation stays healthy (0 discrepancies)
        mockMvc.perform(get("/api/reporting/reconcile").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.healthy").value(true))
                .andExpect(jsonPath("$.invariantDiscrepancies").value(0));
    }
}
