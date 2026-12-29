package com.efss.muahang;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;

/**
 * Đối tượng truyền dữ liệu (DTO) của yêu cầu mua hàng (chống gửi trùng bằng idempotencyKey).
 */
public record DuLieuYeuCauMua(
        @JsonProperty("id") Long maYeuCauMua,
        @JsonProperty("userId") Long maNguoiDung,
        @JsonProperty("idempotencyKey") String khoaChongTrung,
        @JsonProperty("sourceType") String nguonDatMua,
        @JsonProperty("status") String trangThai,
        @JsonProperty("failureReason") String lyDoThatBai,
        @JsonProperty("orderId") Long maDonHang,
        @JsonProperty("processedAt") Instant thoiDiemXuLy,
        @JsonProperty("createdAt") Instant thoiDiemTao
) {}
