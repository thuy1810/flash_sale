package com.efss.sanpham;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

/**
 * Đối tượng truyền dữ liệu (DTO) của sản phẩm gốc trong danh mục hệ thống.
 */
public record DuLieuSanPham(
        @JsonProperty("id") Long maSanPham,
        @JsonProperty("skuCode") String maSku,
        @JsonProperty("name") String tenSanPham,
        @JsonProperty("category") String danhMuc,
        @JsonProperty("brand") String thuongHieu,
        @JsonProperty("supplierCode") String maNhaCungCap,
        @JsonProperty("supplierName") String tenNhaCungCap,
        @JsonProperty("originalPrice") BigDecimal giaGoc,
        @JsonProperty("safetyFloorPrice") BigDecimal giaSanAnToan,
        @JsonProperty("masterStock") int tonKhoGoc,
        @JsonProperty("imageUrl") String duongDanAnh,
        @JsonProperty("description") String moTa,
        @JsonProperty("specs") Map<String, String> thongSoKyThuat,
        @JsonProperty("rating") BigDecimal diemDanhGia,
        @JsonProperty("reviewCount") int soLuotDanhGia,
        @JsonProperty("badge") String nhanHienThi,
        @JsonProperty("isActive") boolean dangKinhDoanh,
        @JsonProperty("createdAt") Instant thoiDiemTao,
        @JsonProperty("updatedAt") Instant thoiDiemCapNhat
) {}
