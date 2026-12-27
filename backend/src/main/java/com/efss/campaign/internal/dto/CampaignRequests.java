package com.efss.campaign.internal.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.Instant;

public final class CampaignRequests {
    private CampaignRequests() {}

    public record CreateCampaignRequest(
            @NotBlank(message = "Tên chiến dịch không được để trống") String campaignName,
            String slug,
            @NotNull(message = "Thời điểm bắt đầu không được để trống") Instant startAt,
            @NotNull(message = "Thời điểm kết thúc không được để trống") Instant endAt,
            Boolean isCombinable,
            String bannerDesktopUrl,
            String bannerMobileUrl
    ) {}

    public record UpdateCampaignRequest(
            String campaignName,
            Instant startAt,
            Instant endAt,
            Boolean isCombinable,
            String bannerDesktopUrl,
            String bannerMobileUrl
    ) {}

    public record ExtendCampaignRequest(
            @NotNull(message = "Vui lòng chọn thời điểm kết thúc mới") Instant newEndAt,
            String reason
    ) {}

    public record CancelCampaignRequest(
            String reason
    ) {}

    public record AddCampaignItemRequest(
            @NotNull(message = "Thiếu mã sản phẩm") Long productId,
            @NotNull @DecimalMin(value = "1000", message = "Giá khuyến mãi tối thiểu 1.000đ") BigDecimal salePrice,
            @NotNull @Min(value = 1, message = "Số lượng phân bổ tối thiểu 1") Integer allocatedQty,
            @NotNull @Min(value = 1, message = "Giới hạn mua mỗi tài khoản tối thiểu 1") Integer maxQtyPerUser
    ) {}

    public record AddByCategoryRequest(
            @NotBlank(message = "Danh mục không được để trống") String category,
            @NotNull @Min(value = 1, message = "Phần trăm giảm giá từ 1% đến 80%") Integer discountPercent,
            @NotNull @Min(value = 1, message = "Số lượng phân bổ tối thiểu 1") Integer allocatedQty,
            @NotNull @Min(value = 1, message = "Giới hạn mua tối thiểu 1") Integer maxQtyPerUser
    ) {}

    public record UpdateCampaignItemRequest(
            BigDecimal salePrice,
            Integer allocatedQty,
            Integer maxQtyPerUser
    ) {}

    public record RestockRequest(
            @NotNull @Min(value = 1, message = "Số lượng nhập thêm phải lớn hơn 0") Integer amount
    ) {}
}
