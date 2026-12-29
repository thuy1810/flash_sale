package com.efss.nguoidung.internal.dulieu;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Tập hợp các mẫu dữ liệu yêu cầu (Request DTO) phục vụ xác thực và quản trị người dùng.
 */
public final class YeuCauXacThuc {
    private YeuCauXacThuc() {}

    /** Yêu cầu đăng ký tài khoản khách hàng mới. */
    public record YeuCauDangKy(
            @JsonProperty("name")
            String ten,
            @JsonProperty("fullName")
            String hoTen,
            @JsonProperty("email")
            @NotBlank(message = "Email không được để trống")
            @Email(message = "Định dạng email không hợp lệ")
            String email,
            @JsonProperty("password")
            @NotBlank(message = "Mật khẩu không được để trống")
            @Size(min = 6, message = "Mật khẩu phải có ít nhất 6 ký tự")
            String matKhau,
            @JsonProperty("twoFactorEnabled")
            Boolean batXacThucHaiLop
    ) {
        /** Xác định họ tên hiển thị ưu tiên fullName, sau đó name, cuối cùng lấy tiền tố email. */
        public String layTenHienThi() {
            if (hoTen != null && !hoTen.isBlank()) return hoTen.trim();
            if (ten != null && !ten.isBlank()) return ten.trim();
            return email.split("@")[0];
        }
    }

    /** Yêu cầu đăng nhập bằng email và mật khẩu (có thể kèm mã OTP). */
    public record YeuCauDangNhap(
            @JsonProperty("email")
            @NotBlank(message = "Email không được để trống")
            @Email(message = "Định dạng email không hợp lệ")
            String email,
            @JsonProperty("password")
            @NotBlank(message = "Mật khẩu không được để trống")
            String matKhau,
            @JsonProperty("otpCode")
            String maOtp
    ) {}

    /** Yêu cầu xác minh mã OTP 2FA trong bước đăng nhập thứ hai. */
    public record YeuCauXacMinhHaiLop(
            @JsonProperty("challengeToken")
            @NotBlank(message = "Thiếu mã phiên xác thực 2FA")
            String maPhienThuThach,
            @JsonProperty("otpCode")
            @NotBlank(message = "Vui lòng nhập mã OTP 6 chữ số")
            String maOtp
    ) {}

    /** Yêu cầu làm mới Access Token bằng Refresh Token. */
    public record YeuCauLamMoiToken(
            @JsonProperty("refreshToken")
            String maLamMoi
    ) {}

    /** Yêu cầu quản trị viên tạo tài khoản người dùng mới. */
    public record YeuCauQuanTriTaoNguoiDung(
            @JsonProperty("fullName")
            @NotBlank(message = "Họ tên không được để trống")
            String hoTen,
            @JsonProperty("email")
            @NotBlank(message = "Email không được để trống")
            @Email
            String email,
            @JsonProperty("password")
            @NotBlank(message = "Mật khẩu không được để trống")
            @Size(min = 6)
            String matKhau,
            @JsonProperty("role")
            @NotBlank(message = "Vai trò không được để trống")
            String vaiTro,
            @JsonProperty("twoFactorEnabled")
            Boolean batXacThucHaiLop
    ) {}

    /** Yêu cầu quản trị viên cập nhật thông tin, vai trò hoặc trạng thái hoạt động của người dùng. */
    public record YeuCauQuanTriCapNhatNguoiDung(
            @JsonProperty("fullName")
            String hoTen,
            @JsonProperty("role")
            String vaiTro,
            @JsonProperty("isActive")
            Boolean dangHoatDong,
            @JsonProperty("twoFactorEnabled")
            Boolean batXacThucHaiLop
    ) {}
}
