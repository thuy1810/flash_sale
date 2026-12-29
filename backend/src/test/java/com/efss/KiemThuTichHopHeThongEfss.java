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

/**
 * Bộ kiểm thử tích hợp toàn diện cho hệ thống EFSS:
 * RBAC 5 vai trò, 2FA OTP, quy tắc chiến dịch, chống gửi trùng (Idempotency),
 * giới hạn mua/tài khoản, Circuit Breaker thanh toán, Webhook HMAC-SHA256 và tranh mua 20 luồng đồng thời.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class KiemThuTichHopHeThongEfss {

    @Autowired
    private MockMvc giaLapMvc;

    @Autowired
    private ObjectMapper boChuyenDoiJson;

    private String dangNhapKhachHang(String email) throws Exception {
        return dangNhapVoiXacThucHaiLop(email);
    }

    private String dangNhapVoiXacThucHaiLop(String email) throws Exception {
        MvcResult buoc1 = giaLapMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"password123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requiresTwoFactor").value(true))
                .andReturn();
        JsonNode nutJson = boChuyenDoiJson.readTree(buoc1.getResponse().getContentAsString());
        String maThuThach = nutJson.get("challengeToken").asText();
        String maOtp = nutJson.get("devOtpHint").asText();

        MvcResult buoc2 = giaLapMvc.perform(post("/api/auth/verify-2fa")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"challengeToken\":\"" + maThuThach + "\",\"otpCode\":\"" + maOtp + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return boChuyenDoiJson.readTree(buoc2.getResponse().getContentAsString()).get("accessToken").asText();
    }

    @Test
    void kiemTraPhanQuyenRbac5VaiTroVaChanBuyer() throws Exception {
        String tokenKhach = dangNhapKhachHang("user@example.com");
        String tokenKinhDoanh = dangNhapVoiXacThucHaiLop("merchandiser@example.com");
        String tokenHoTro = dangNhapVoiXacThucHaiLop("support@example.com");
        String tokenVanHanh = dangNhapVoiXacThucHaiLop("ops@example.com");
        String tokenQuanTri = dangNhapVoiXacThucHaiLop("admin@example.com");

        // Chưa đăng nhập -> 401
        giaLapMvc.perform(get("/admin/dashboard")).andExpect(status().isUnauthorized());

        // BUYER bị chặn (403) trên mọi đường dẫn quản trị
        giaLapMvc.perform(get("/admin/dashboard").header("Authorization", "Bearer " + tokenKhach))
                .andExpect(status().isForbidden());
        giaLapMvc.perform(get("/api/admin/users").header("Authorization", "Bearer " + tokenKhach))
                .andExpect(status().isForbidden());

        // SALES_SUPPORT: được xem tổng quan, bị chặn tạo chiến dịch (403)
        giaLapMvc.perform(get("/admin/dashboard").header("Authorization", "Bearer " + tokenHoTro))
                .andExpect(status().isOk());
        giaLapMvc.perform(post("/api/admin/campaigns")
                        .header("Authorization", "Bearer " + tokenHoTro)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"campaignName\":\"Thu nghiem\",\"startAt\":\"" + Instant.now().plus(1, ChronoUnit.HOURS) + "\",\"endAt\":\"" + Instant.now().plus(2, ChronoUnit.HOURS) + "\"}"))
                .andExpect(status().isForbidden());

        // MERCHANDISER: bị chặn quản trị tài khoản (403), được xem báo cáo tổng hợp
        giaLapMvc.perform(get("/api/admin/users").header("Authorization", "Bearer " + tokenKinhDoanh))
                .andExpect(status().isForbidden());
        giaLapMvc.perform(get("/api/reporting/summary").header("Authorization", "Bearer " + tokenKinhDoanh))
                .andExpect(status().isOk());

        // OPERATIONS: được đối soát tồn kho, bị chặn quản trị tài khoản
        giaLapMvc.perform(get("/api/reporting/reconcile").header("Authorization", "Bearer " + tokenVanHanh))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.healthy").value(true));
        giaLapMvc.perform(get("/api/admin/users").header("Authorization", "Bearer " + tokenVanHanh))
                .andExpect(status().isForbidden());

        // ADMIN: toàn quyền quản trị tài khoản, bị chặn tự đặt mua Flash Sale (tách bạch nhiệm vụ)
        giaLapMvc.perform(get("/api/admin/users").header("Authorization", "Bearer " + tokenQuanTri))
                .andExpect(status().isOk());
        giaLapMvc.perform(post("/api/purchase/buy-now")
                        .header("Authorization", "Bearer " + tokenQuanTri)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\":[{\"productId\":1,\"quantity\":1}],\"idempotencyKey\":\"admin-blocked\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void kiemTraRangBuocChienDichVaGiaSanAnToan() throws Exception {
        String tokenKinhDoanh = dangNhapVoiXacThucHaiLop("merchandiser@example.com");

        // Chặn thời điểm mở bán trong quá khứ
        giaLapMvc.perform(post("/api/admin/campaigns")
                        .header("Authorization", "Bearer " + tokenKinhDoanh)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"campaignName\":\"Qua khu\",\"startAt\":\"" + Instant.now().minus(2, ChronoUnit.HOURS)
                                + "\",\"endAt\":\"" + Instant.now().plus(1, ChronoUnit.HOURS) + "\"}"))
                .andExpect(status().isBadRequest());

        // Tạo chiến dịch sắp mở bán hợp lệ
        MvcResult daTao = giaLapMvc.perform(post("/api/admin/campaigns")
                        .header("Authorization", "Bearer " + tokenKinhDoanh)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"campaignName\":\"Chien dich kiem thu hop le\",\"startAt\":\"" + Instant.now().plus(2, ChronoUnit.HOURS)
                                + "\",\"endAt\":\"" + Instant.now().plus(4, ChronoUnit.HOURS) + "\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long maChienDich = boChuyenDoiJson.readTree(daTao.getResponse().getContentAsString()).get("id").asLong();

        // Chặn giá khuyến mãi >= giá gốc
        giaLapMvc.perform(post("/api/admin/campaigns/" + maChienDich + "/items")
                        .header("Authorization", "Bearer " + tokenKinhDoanh)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":2,\"salePrice\":99999999,\"allocatedQty\":5,\"maxQtyPerUser\":2}"))
                .andExpect(status().isBadRequest());

        // Chặn vi phạm giá sàn an toàn (sản phẩm #2 có giá sàn = 22.000.000)
        giaLapMvc.perform(post("/api/admin/campaigns/" + maChienDich + "/items")
                        .header("Authorization", "Bearer " + tokenKinhDoanh)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":2,\"salePrice\":5000000,\"allocatedQty\":5,\"maxQtyPerUser\":2}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void kiemTraChongTrungThanhToanNgatMachVaGioiHanMua() throws Exception {
        String tokenKhach = dangNhapKhachHang("user2@example.com");
        String tokenQuanTri = dangNhapVoiXacThucHaiLop("admin@example.com");

        // 1. Mua hàng + Chống gửi trùng (Idempotency)
        String khoaChongTrung = "test-idem-" + UUID.randomUUID();
        MvcResult ketQua1 = giaLapMvc.perform(post("/api/purchase/buy-now")
                        .header("Authorization", "Bearer " + tokenKhach)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\":[{\"productId\":2,\"quantity\":2}],\"idempotencyKey\":\"" + khoaChongTrung + "\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long maDonHang = boChuyenDoiJson.readTree(ketQua1.getResponse().getContentAsString()).get("order").get("id").asLong();

        // Gửi lặp cùng idempotencyKey -> trả đúng mã đơn ban đầu
        MvcResult ketQua2 = giaLapMvc.perform(post("/api/purchase/buy-now")
                        .header("Authorization", "Bearer " + tokenKhach)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\":[{\"productId\":2,\"quantity\":2}],\"idempotencyKey\":\"" + khoaChongTrung + "\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        assertThat(boChuyenDoiJson.readTree(ketQua2.getResponse().getContentAsString()).get("order").get("id").asLong())
                .isEqualTo(maDonHang);

        // 2. Giới hạn mua mỗi tài khoản: sản phẩm #2 tối đa 3, đã giữ 2 -> mua thêm 2 phải bị chặn
        giaLapMvc.perform(post("/api/purchase/buy-now")
                        .header("Authorization", "Bearer " + tokenKhach)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\":[{\"productId\":2,\"quantity\":2}],\"idempotencyKey\":\"" + UUID.randomUUID() + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PURCHASE_LIMIT_EXCEEDED"));

        // 3. Cổng thanh toán lỗi/timeout -> 503, đơn giữ nguyên PENDING_PAYMENT, gian hàng vẫn hoạt động 200 OK
        giaLapMvc.perform(post("/api/orders/" + maDonHang + "/pay")
                        .header("Authorization", "Bearer " + tokenKhach)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"paymentIdempotencyKey\":\"pay-err-1\",\"simulateMode\":\"TIMEOUT_ERROR\"}"))
                .andExpect(status().isServiceUnavailable());

        giaLapMvc.perform(get("/api/products")).andExpect(status().isOk());

        // 4. Thanh toán thất bại -> hoàn kho ngay lập tức
        giaLapMvc.perform(post("/api/orders/" + maDonHang + "/pay")
                        .header("Authorization", "Bearer " + tokenKhach)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"paymentIdempotencyKey\":\"pay-fail-1\",\"simulateMode\":\"FAILED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FAILED"));

        // 5. Webhook giả mạo chữ ký HMAC-SHA256 bị từ chối với HTTP 403
        giaLapMvc.perform(post("/api/payments/webhook")
                        .header("X-Payment-Signature", "fake-signature")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"orderId\":" + maDonHang + ",\"provider\":\"MOCK_PAY\",\"providerTxnRef\":\"tx-fake\",\"status\":\"SUCCEEDED\",\"amount\":1000}"))
                .andExpect(status().isForbidden());

        // 6. Webhook gửi lặp 2 lần được xử lý an toàn trên đơn mới
        MvcResult ketQua3 = giaLapMvc.perform(post("/api/purchase/buy-now")
                        .header("Authorization", "Bearer " + tokenKhach)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\":[{\"productId\":2,\"quantity\":1}],\"idempotencyKey\":\"" + UUID.randomUUID() + "\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long maDonHang2 = boChuyenDoiJson.readTree(ketQua3.getResponse().getContentAsString()).get("order").get("id").asLong();

        giaLapMvc.perform(post("/api/orders/" + maDonHang2 + "/pay")
                        .header("Authorization", "Bearer " + tokenKhach)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"paymentIdempotencyKey\":\"pay-dup-" + UUID.randomUUID() + "\",\"simulateMode\":\"DUPLICATE_WEBHOOK\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID"))
                .andExpect(jsonPath("$.duplicateReplayHandledSafely").value(true));

        // 7. Đối soát bất biến tồn kho: không có sai lệch (diff == 0)
        giaLapMvc.perform(get("/api/reporting/reconcile").header("Authorization", "Bearer " + tokenQuanTri))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.healthy").value(true))
                .andExpect(jsonPath("$.invariantDiscrepancies").value(0));
    }

    @Test
    void kiemTraTranhMuaDongThoi20YeuCauChongBanVuotTonKho() throws Exception {
        String tokenKhach = dangNhapKhachHang("user3@example.com");
        String tokenQuanTri = dangNhapVoiXacThucHaiLop("admin@example.com");

        int tongSoYeuCau = 20;
        ExecutorService nhomLuong = Executors.newFixedThreadPool(10);
        CountDownLatch chotSanSang = new CountDownLatch(tongSoYeuCau);
        CountDownLatch chotBatDau = new CountDownLatch(1);
        AtomicInteger soThanhCong = new AtomicInteger();
        AtomicInteger soTuChoi = new AtomicInteger();

        List<Future<?>> danhSachTacVu = new ArrayList<>();
        for (int chiSo = 0; chiSo < tongSoYeuCau; chiSo++) {
            final String khoa = "conc-" + chiSo + "-" + UUID.randomUUID();
            danhSachTacVu.add(nhomLuong.submit(() -> {
                chotSanSang.countDown();
                try {
                    chotBatDau.await();
                    MvcResult ketQua = giaLapMvc.perform(post("/reservations")
                                    .header("Authorization", "Bearer " + tokenKhach)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content("{\"items\":[{\"productId\":1,\"quantity\":6}],\"idempotencyKey\":\"" + khoa + "\"}"))
                            .andReturn();
                    if (ketQua.getResponse().getStatus() == 201) {
                        soThanhCong.incrementAndGet();
                    } else {
                        soTuChoi.incrementAndGet();
                    }
                } catch (Exception ngoaiLe) {
                    soTuChoi.incrementAndGet();
                }
            }));
        }

        chotSanSang.await(10, TimeUnit.SECONDS);
        chotBatDau.countDown();
        for (Future<?> tacVu : danhSachTacVu) {
            tacVu.get(30, TimeUnit.SECONDS);
        }
        nhomLuong.shutdown();

        // 100 tồn kho / 6 mỗi yêu cầu = tối đa 16 thành công (96 sản phẩm), 4 bị từ chối, còn lại đúng 4
        assertThat(soThanhCong.get()).isEqualTo(16);
        assertThat(soTuChoi.get()).isEqualTo(4);

        MvcResult sp1 = giaLapMvc.perform(get("/products/1")).andExpect(status().isOk()).andReturn();
        JsonNode nutSp1 = boChuyenDoiJson.readTree(sp1.getResponse().getContentAsString());
        assertThat(nutSp1.get("availableStock").asInt()).isEqualTo(4);
        assertThat(nutSp1.get("reservedStock").asInt()).isEqualTo(96);

        // Xác nhận đối soát bất biến kho vẫn chính xác tuyệt đối
        giaLapMvc.perform(get("/api/reporting/reconcile").header("Authorization", "Bearer " + tokenQuanTri))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.healthy").value(true))
                .andExpect(jsonPath("$.invariantDiscrepancies").value(0));
    }
}
