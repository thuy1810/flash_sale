package com.efss.dungchung;

import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Bộ điều khiển API hạ tầng hệ thống: đồng bộ giờ máy chủ, sinh CAPTCHA và giám sát tổng thể.
 */
@RestController
public class BoDieuKhienHeThong {
    private final DichVuCaptcha dichVuCaptcha;
    private final DichVuBoDem dichVuBoDem;
    private final DichVuOutbox dichVuOutbox;
    private final DichVuGioiHanTanSuat dichVuGioiHanTanSuat;
    private final BoPhatSuKienThoiGianThuc boPhatSuKien;
    private final CircuitBreakerRegistry boQuanLyNgatMach;

    public BoDieuKhienHeThong(
            DichVuCaptcha dichVuCaptcha,
            DichVuBoDem dichVuBoDem,
            DichVuOutbox dichVuOutbox,
            DichVuGioiHanTanSuat dichVuGioiHanTanSuat,
            BoPhatSuKienThoiGianThuc boPhatSuKien,
            CircuitBreakerRegistry boQuanLyNgatMach
    ) {
        this.dichVuCaptcha = dichVuCaptcha;
        this.dichVuBoDem = dichVuBoDem;
        this.dichVuOutbox = dichVuOutbox;
        this.dichVuGioiHanTanSuat = dichVuGioiHanTanSuat;
        this.boPhatSuKien = boPhatSuKien;
        this.boQuanLyNgatMach = boQuanLyNgatMach;
    }

    /** Trả giờ chuẩn máy chủ phục vụ đồng bộ đồng hồ đếm ngược Flash Sale (sai lệch <= 1s). */
    @GetMapping("/api/system/server-time")
    public Map<String, Object> layGioMayChu() {
        Instant hienTai = Instant.now();
        return Map.of(
                "serverTimeIso", hienTai.toString(),
                "epochMillis", hienTai.toEpochMilli()
        );
    }

    /** Tạo thử thách CAPTCHA chống bot gửi yêu cầu mua hàng tự động. */
    @GetMapping("/api/auth/captcha")
    public Map<String, Object> taoCaptcha() {
        return dichVuCaptcha.taoThuThach();
    }

    /** Cung cấp thông số giám sát Cache, Outbox, Rate Limit, WebSocket và Circuit Breaker cho cổng quản trị. */
    @GetMapping({"/api/admin/monitoring", "/admin/monitoring"})
    @PreAuthorize("hasAnyRole('ADMIN','OPERATIONS','MERCHANDISER','SALES_SUPPORT')")
    public Map<String, Object> giamSatHeThong() {
        var ngatMach = boQuanLyNgatMach.circuitBreaker("paymentGateway");
        Map<String, Object> thongTinNgatMach = new LinkedHashMap<>();
        thongTinNgatMach.put("name", ngatMach.getName());
        thongTinNgatMach.put("state", ngatMach.getState().name());
        thongTinNgatMach.put("failureRate", ngatMach.getMetrics().getFailureRate());
        thongTinNgatMach.put("numberOfFailedCalls", ngatMach.getMetrics().getNumberOfFailedCalls());
        thongTinNgatMach.put("numberOfSuccessfulCalls", ngatMach.getMetrics().getNumberOfSuccessfulCalls());

        Map<String, Object> ketQua = new LinkedHashMap<>();
        ketQua.put("serverTime", Instant.now().toString());
        ketQua.put("cache", dichVuBoDem.layThongKe());
        ketQua.put("outbox", dichVuOutbox.layThongKe());
        ketQua.put("rateLimitBlockedCount", dichVuGioiHanTanSuat.laySoLuotBiChan());
        ketQua.put("realtimeConnectedClients", boPhatSuKien.laySoMayKhachKetNoi());
        ketQua.put("paymentCircuitBreaker", thongTinNgatMach);
        return ketQua;
    }
}
