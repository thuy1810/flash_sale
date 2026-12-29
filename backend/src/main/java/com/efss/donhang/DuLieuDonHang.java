package com.efss.donhang;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Đối tượng truyền dữ liệu (DTO) của đơn hàng Flash Sale.
 */
public record DuLieuDonHang(
        @JsonProperty("id") Long maDonHang,
        @JsonProperty("orderCode") String soDonHang,
        @JsonProperty("userId") Long maNguoiDung,
        @JsonProperty("purchaseRequestId") Long maYeuCauMua,
        @JsonProperty("totalAmount") BigDecimal tongThanhToan,
        @JsonProperty("discountAmount") BigDecimal tongGiamGia,
        @JsonProperty("status") String trangThai,
        @JsonProperty("paymentExpiresAt") Instant hanThanhToan,
        @JsonProperty("paidAt") Instant thanhToanLuc,
        @JsonProperty("createdAt") Instant thoiDiemTao,
        @JsonProperty("items") List<DuLieuDongDonHang> danhSachMatHang
) {}
