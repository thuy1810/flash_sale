package com.efss.sanpham.internal.dulieu;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.Map;

/**
 * Tập hợp các mẫu dữ liệu yêu cầu (Request DTO) phục vụ tạo, cập nhật và nhập kho sản phẩm gốc.
 */
public final class YeuCauSanPham {
    private YeuCauSanPham() {}

    /** Yêu cầu tạo sản phẩm gốc mới trong danh mục hệ thống. */
    public record YeuCauTaoSanPham(
            @JsonProperty("skuCode")
            String maSku,
            @JsonProperty("name")
            @NotBlank(message = "Tên sản phẩm không được để trống")
            String tenSanPham,
            @JsonProperty("category")
            @NotBlank(message = "Danh mục không được để trống")
            String danhMuc,
            @JsonProperty("brand")
            @NotBlank(message = "Thương hiệu không được để trống")
            String thuongHieu,
            @JsonProperty("supplierCode")
            String maNhaCungCap,
            @JsonProperty("supplierName")
            String tenNhaCungCap,
            @JsonProperty("originalPrice")
            @NotNull
            @DecimalMin(value = "1000", message = "Giá niêm yết tối thiểu 1.000đ")
            BigDecimal giaGoc,
            @JsonProperty("price")
            BigDecimal giaBan,
            @JsonProperty("safetyFloorPrice")
            BigDecimal giaSanAnToan,
            @JsonProperty("totalStock")
            @NotNull
            @Min(value = 0, message = "Tồn kho không được âm")
            Integer tongTonKho,
            @JsonProperty("imageUrl")
            String duongDanAnh,
            @JsonProperty("description")
            String moTa,
            @JsonProperty("specs")
            Map<String, String> thongSoKyThuat,
            @JsonProperty("badge")
            String nhanHienThi
    ) {}

    /** Yêu cầu cập nhật thông tin sản phẩm gốc. */
    public record YeuCauCapNhatSanPham(
            @JsonProperty("name")
            String tenSanPham,
            @JsonProperty("category")
            String danhMuc,
            @JsonProperty("brand")
            String thuongHieu,
            @JsonProperty("supplierCode")
            String maNhaCungCap,
            @JsonProperty("supplierName")
            String tenNhaCungCap,
            @JsonProperty("originalPrice")
            BigDecimal giaGoc,
            @JsonProperty("safetyFloorPrice")
            BigDecimal giaSanAnToan,
            @JsonProperty("imageUrl")
            String duongDanAnh,
            @JsonProperty("description")
            String moTa,
            @JsonProperty("specs")
            Map<String, String> thongSoKyThuat,
            @JsonProperty("badge")
            String nhanHienThi,
            @JsonProperty("isActive")
            Boolean dangKinhDoanh
    ) {}

    /** Yêu cầu nhập thêm số lượng vào tồn kho gốc. */
    public record YeuCauNhapThemKho(
            @JsonProperty("amount")
            @NotNull
            @Min(value = 1, message = "Số lượng nhập thêm phải lớn hơn 0")
            Integer soLuong
    ) {}
}
