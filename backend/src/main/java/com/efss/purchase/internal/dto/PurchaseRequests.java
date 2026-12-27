package com.efss.purchase.internal.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public final class PurchaseRequests {
    private PurchaseRequests() {}

    public record PurchaseItemInput(
            Long productId,
            Long campaignItemId,
            @NotNull(message = "Thiếu số lượng mua")
            @Min(value = 1, message = "Số lượng mua tối thiểu là 1")
            Integer quantity
    ) {}

    public record CreatePurchaseRequest(
            @NotEmpty(message = "Danh sách sản phẩm không được để trống")
            @Valid
            List<PurchaseItemInput> items,
            String idempotencyKey,
            String sourceType,
            Boolean asyncQueue
    ) {}

    public record CreateOrderFromReservationRequest(
            @NotNull(message = "Thiếu mã giữ chỗ") Long reservationId,
            String idempotencyKey
    ) {}

    public record AddCartItemRequest(
            Long productId,
            Long campaignItemId,
            @NotNull @Min(value = 1, message = "Số lượng phải >= 1") Integer quantity
    ) {}

    public record UpdateCartItemRequest(
            @NotNull @Min(value = 0, message = "Số lượng không được âm") Integer quantity
    ) {}
}
