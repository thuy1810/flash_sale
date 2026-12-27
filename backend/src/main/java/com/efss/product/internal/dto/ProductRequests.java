package com.efss.product.internal.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.Map;

public final class ProductRequests {
    private ProductRequests() {}

    public record CreateProductRequest(
            String skuCode,
            @NotBlank(message = "Tên sản phẩm không được để trống") String name,
            @NotBlank(message = "Danh mục không được để trống") String category,
            @NotBlank(message = "Thương hiệu không được để trống") String brand,
            String supplierCode,
            String supplierName,
            @NotNull @DecimalMin(value = "1000", message = "Giá niêm yết tối thiểu 1.000đ") BigDecimal originalPrice,
            BigDecimal price,
            BigDecimal safetyFloorPrice,
            @NotNull @Min(value = 0, message = "Tồn kho không được âm") Integer totalStock,
            String imageUrl,
            String description,
            Map<String, String> specs,
            String badge
    ) {}

    public record UpdateProductRequest(
            String name,
            String category,
            String brand,
            String supplierCode,
            String supplierName,
            BigDecimal originalPrice,
            BigDecimal safetyFloorPrice,
            String imageUrl,
            String description,
            Map<String, String> specs,
            String badge,
            Boolean isActive
    ) {}

    public record RestockRequest(
            @NotNull @Min(value = 1, message = "Số lượng nhập thêm phải lớn hơn 0") Integer amount
    ) {}
}
