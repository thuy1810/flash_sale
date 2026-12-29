package com.efss.thanhtoan.internal.dulieu;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/**
 * Tập hợp các đối tượng yêu cầu (Request DTO) dùng cho API thanh toán, webhook và cấu hình cổng giả lập.
 */
public final class YeuCauThanhToan {
    private YeuCauThanhToan() {}

    public record YeuCauThanhToanDonHang(
            @JsonProperty("paymentIdempotencyKey")
            String khoaChongTrungThanhToan,
            @JsonProperty("provider")
            String nhaCungCap,
            @JsonProperty("simulateMode")
            String cheDoGiaLap // SUCCESS | FAILED | TIMEOUT_ERROR | DUPLICATE_WEBHOOK
    ) {}

    public record YeuCauWebhookThanhToan(
            @JsonProperty("orderId")
            @NotNull Long maDonHang,
            @JsonProperty("provider")
            @NotBlank String nhaCungCap,
            @JsonProperty("providerTxnRef")
            @NotBlank String maThamChieuCong,
            @JsonProperty("status")
            @NotBlank String trangThai, // SUCCEEDED | FAILED
            @JsonProperty("amount")
            @NotNull BigDecimal soTien
    ) {}

    public record YeuCauCauHinhCongGiaLap(
            @JsonProperty("forceGatewayOutage")
            Boolean batGiaLapSuCoCong,
            @JsonProperty("artificialDelayMs")
            Integer doTreGiaLapMs
    ) {}
}
