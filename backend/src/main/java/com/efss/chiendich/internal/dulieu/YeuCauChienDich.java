package com.efss.chiendich.internal.dulieu;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Tập hợp các đối tượng yêu cầu (Request DTO) dùng cho API quản trị chiến dịch Flash Sale.
 */
public final class YeuCauChienDich {
    private YeuCauChienDich() {}

    public record YeuCauTaoChienDich(
            @JsonProperty("campaignName")
            @NotBlank(message = "Tên chiến dịch không được để trống")
            String tenChienDich,
            @JsonProperty("slug")
            String duongDanTinh,
            @JsonProperty("startAt")
            @NotNull(message = "Thời điểm bắt đầu không được để trống")
            Instant batDauLuc,
            @JsonProperty("endAt")
            @NotNull(message = "Thời điểm kết thúc không được để trống")
            Instant ketThucLuc,
            @JsonProperty("isCombinable")
            Boolean choPhepKetHopUuDai,
            @JsonProperty("bannerDesktopUrl")
            String anhBiaMayTinh,
            @JsonProperty("bannerMobileUrl")
            String anhBiaDiDong
    ) {}

    public record YeuCauCapNhatChienDich(
            @JsonProperty("campaignName")
            String tenChienDich,
            @JsonProperty("startAt")
            Instant batDauLuc,
            @JsonProperty("endAt")
            Instant ketThucLuc,
            @JsonProperty("isCombinable")
            Boolean choPhepKetHopUuDai,
            @JsonProperty("bannerDesktopUrl")
            String anhBiaMayTinh,
            @JsonProperty("bannerMobileUrl")
            String anhBiaDiDong
    ) {}

    public record YeuCauGiaHanChienDich(
            @JsonProperty("newEndAt")
            @NotNull(message = "Vui lòng chọn thời điểm kết thúc mới")
            Instant ketThucMoiLuc,
            @JsonProperty("reason")
            String lyDo
    ) {}

    public record YeuCauHuyChienDich(
            @JsonProperty("reason")
            String lyDo
    ) {}

    public record YeuCauThemMucChienDich(
            @JsonProperty("productId")
            @NotNull(message = "Thiếu mã sản phẩm")
            Long maSanPham,
            @JsonProperty("salePrice")
            @NotNull @DecimalMin(value = "1000", message = "Giá khuyến mãi tối thiểu 1.000đ")
            BigDecimal giaKhuyenMai,
            @JsonProperty("allocatedQty")
            @NotNull @Min(value = 1, message = "Số lượng phân bổ tối thiểu 1")
            Integer soLuongPhanBo,
            @JsonProperty("maxQtyPerUser")
            @NotNull @Min(value = 1, message = "Giới hạn mua mỗi tài khoản tối thiểu 1")
            Integer gioiHanMoiNguoi
    ) {}

    public record YeuCauThemTheoDanhMuc(
            @JsonProperty("category")
            @NotBlank(message = "Danh mục không được để trống")
            String danhMuc,
            @JsonProperty("discountPercent")
            @NotNull @Min(value = 1, message = "Phần trăm giảm giá từ 1% đến 80%")
            Integer phanTramGiamGia,
            @JsonProperty("allocatedQty")
            @NotNull @Min(value = 1, message = "Số lượng phân bổ tối thiểu 1")
            Integer soLuongPhanBo,
            @JsonProperty("maxQtyPerUser")
            @NotNull @Min(value = 1, message = "Giới hạn mua tối thiểu 1")
            Integer gioiHanMoiNguoi
    ) {}

    public record YeuCauCapNhatMucChienDich(
            @JsonProperty("salePrice")
            BigDecimal giaKhuyenMai,
            @JsonProperty("allocatedQty")
            Integer soLuongPhanBo,
            @JsonProperty("maxQtyPerUser")
            Integer gioiHanMoiNguoi
    ) {}

    public record YeuCauNhapThemKho(
            @JsonProperty("amount")
            @NotNull @Min(value = 1, message = "Số lượng nhập thêm phải lớn hơn 0")
            Integer soLuongThem
    ) {}
}
