package com.efss.muahang.internal.dulieu;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * Tập hợp các DTO dữ liệu đầu vào cho API Giỏ hàng và Điều phối Mua hàng.
 */
public final class YeuCauMuaHang {
    private YeuCauMuaHang() {}

    /** Thông tin một dòng sản phẩm khách hàng muốn đặt mua. */
    public record MatHangDatMua(
            @JsonProperty("productId") Long maSanPham,
            @JsonProperty("campaignItemId") Long maMucChienDich,
            @JsonProperty("quantity")
            @NotNull(message = "Thiếu số lượng mua")
            @Min(value = 1, message = "Số lượng mua tối thiểu là 1")
            Integer soLuong
    ) {}

    /** Yêu cầu tạo giao dịch mua ngay, thanh toán giỏ hàng hoặc giữ chỗ. */
    public record YeuCauTaoMuaHang(
            @JsonProperty("items")
            @NotEmpty(message = "Danh sách sản phẩm không được để trống")
            @Valid
            List<MatHangDatMua> danhSachMatHang,
            @JsonProperty("idempotencyKey") String khoaChongTrung,
            @JsonProperty("sourceType") String nguonDatMua,
            @JsonProperty("asyncQueue") Boolean hangDoiBatDongBo
    ) {}

    /** Yêu cầu lấy hoặc xác nhận đơn hàng từ mã phiên giữ chỗ (tương thích ngược). */
    public record YeuCauTaoDonTuGiuCho(
            @JsonProperty("reservationId")
            @NotNull(message = "Thiếu mã giữ chỗ")
            Long maGiuCho,
            @JsonProperty("idempotencyKey") String khoaChongTrung
    ) {}

    /** Yêu cầu thêm sản phẩm vào giỏ hàng phía máy chủ. */
    public record YeuCauThemVaoGioHang(
            @JsonProperty("productId") Long maSanPham,
            @JsonProperty("campaignItemId") Long maMucChienDich,
            @JsonProperty("quantity")
            @NotNull
            @Min(value = 1, message = "Số lượng phải >= 1")
            Integer soLuong
    ) {}

    /** Yêu cầu cập nhật số lượng của một dòng sản phẩm trong giỏ hàng. */
    public record YeuCauCapNhatMucGioHang(
            @JsonProperty("quantity")
            @NotNull
            @Min(value = 0, message = "Số lượng không được âm")
            Integer soLuong
    ) {}
}
