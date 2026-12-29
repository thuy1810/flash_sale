package com.efss.tonkho;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;

/**
 * Đối tượng truyền dữ liệu (DTO) thể hiện một phiên giữ hàng 10 phút trong kho chiến dịch.
 */
public record DuLieuGiuHang(
        @JsonProperty("id") Long maPhienGiu,
        @JsonProperty("campaignItemId") Long maMucChienDich,
        @JsonProperty("userId") Long maNguoiDung,
        @JsonProperty("purchaseRequestId") Long maYeuCauMua,
        @JsonProperty("orderId") Long maDonHang,
        @JsonProperty("quantity") int soLuong,
        @JsonProperty("status") String trangThai,
        @JsonProperty("expiresAt") Instant hetHanLuc,
        @JsonProperty("releasedAt") Instant giaiPhongLuc,
        @JsonProperty("createdAt") Instant thoiDiemTao
) {}
