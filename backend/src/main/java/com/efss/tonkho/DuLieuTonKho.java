package com.efss.tonkho;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;

/**
 * Đối tượng truyền dữ liệu (DTO) thể hiện tồn kho phân bổ cho một mặt hàng trong chiến dịch Flash Sale.
 */
public record DuLieuTonKho(
        @JsonProperty("id") Long maTonKho,
        @JsonProperty("campaignItemId") Long maMucChienDich,
        @JsonProperty("allocatedQty") int soLuongPhanBo,
        @JsonProperty("remainingQty") int tonKhaDung,
        @JsonProperty("heldQty") int dangGiu,
        @JsonProperty("soldQty") int daBan,
        @JsonProperty("version") long phienBan,
        @JsonProperty("updatedAt") Instant thoiDiemCapNhat
) {}
