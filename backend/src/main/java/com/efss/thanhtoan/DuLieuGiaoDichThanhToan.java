package com.efss.thanhtoan;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * Đối tượng truyền dữ liệu (DTO) của giao dịch thanh toán qua cổng thanh toán.
 */
public record DuLieuGiaoDichThanhToan(
        @JsonProperty("id") Long maGiaoDich,
        @JsonProperty("orderId") Long maDonHang,
        @JsonProperty("provider") String nhaCungCap,
        @JsonProperty("providerTxnRef") String maThamChieuCong,
        @JsonProperty("amount") BigDecimal soTien,
        @JsonProperty("status") String trangThai,
        @JsonProperty("createdAt") Instant thoiDiemTao
) {}
