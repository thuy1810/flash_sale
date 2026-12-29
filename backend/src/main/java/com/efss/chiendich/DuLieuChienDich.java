package com.efss.chiendich;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;

/**
 * Đối tượng truyền dữ liệu (DTO) của chiến dịch Flash Sale.
 */
public record DuLieuChienDich(
        @JsonProperty("id") Long maChienDich,
        @JsonProperty("campaignName") String tenChienDich,
        @JsonProperty("slug") String duongDanTinh,
        @JsonProperty("startAt") Instant batDauLuc,
        @JsonProperty("endAt") Instant ketThucLuc,
        @JsonProperty("status") String trangThai,
        @JsonProperty("isCombinable") boolean choPhepKetHopUuDai,
        @JsonProperty("bannerDesktopUrl") String anhBiaMayTinh,
        @JsonProperty("bannerMobileUrl") String anhBiaDiDong,
        @JsonProperty("createdBy") Long nguoiTao,
        @JsonProperty("createdAt") Instant thoiDiemTao,
        @JsonProperty("itemCount") int soLuongMatHang
) {}
