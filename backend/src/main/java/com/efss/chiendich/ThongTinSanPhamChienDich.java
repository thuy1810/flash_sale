package com.efss.chiendich;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

/**
 * Đối tượng tổng hợp hiển thị sản phẩm Flash Sale trên gian hàng (kết hợp Sản phẩm + Chiến dịch + Tồn kho).
 */
public record ThongTinSanPhamChienDich(
        @JsonProperty("id") Long maSanPham,
        @JsonProperty("campaignItemId") Long maMucChienDich,
        @JsonProperty("campaignId") Long maChienDich,
        @JsonProperty("campaignName") String tenChienDich,
        @JsonProperty("campaignStatus") String trangThaiChienDich,
        @JsonProperty("campaignStartAt") Instant batDauChienDich,
        @JsonProperty("campaignEndAt") Instant ketThucChienDich,
        @JsonProperty("skuCode") String maSku,
        @JsonProperty("name") String tenSanPham,
        @JsonProperty("category") String danhMuc,
        @JsonProperty("brand") String thuongHieu,
        @JsonProperty("supplierCode") String maNhaCungCap,
        @JsonProperty("supplierName") String tenNhaCungCap,
        @JsonProperty("price") BigDecimal giaKhuyenMai,
        @JsonProperty("originalPrice") BigDecimal giaGoc,
        @JsonProperty("safetyFloorPrice") BigDecimal giaSanAnToan,
        @JsonProperty("maxQtyPerUser") int gioiHanMoiNguoi,
        @JsonProperty("imageUrl") String duongDanAnh,
        @JsonProperty("description") String moTa,
        @JsonProperty("specs") Map<String, String> thongSoKyThuat,
        @JsonProperty("rating") BigDecimal diemDanhGia,
        @JsonProperty("reviewCount") int soLuotDanhGia,
        @JsonProperty("badge") String nhanHienThi,
        @JsonProperty("isFlashSale") boolean laFlashSale,
        @JsonProperty("totalStock") int tongTonKho,
        @JsonProperty("availableStock") int tonKhaDung,
        @JsonProperty("reservedStock") int dangGiu,
        @JsonProperty("soldStock") int daBan,
        @JsonProperty("masterStock") int tonKhoGoc,
        @JsonProperty("createdAt") Instant thoiDiemTao,
        @JsonProperty("updatedAt") Instant thoiDiemCapNhat
) {}
