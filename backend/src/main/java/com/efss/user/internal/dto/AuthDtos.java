package com.efss.user.internal.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class AuthDtos {
    private AuthDtos() {}

    public record RegisterRequest(
            String name,
            String fullName,
            @NotBlank(message = "Email không được để trống")
            @Email(message = "Định dạng email không hợp lệ")
            String email,
            @NotBlank(message = "Mật khẩu không được để trống")
            @Size(min = 6, message = "Mật khẩu phải có ít nhất 6 ký tự")
            String password,
            Boolean twoFactorEnabled
    ) {
        public String resolvedName() {
            if (fullName != null && !fullName.isBlank()) return fullName.trim();
            if (name != null && !name.isBlank()) return name.trim();
            return email.split("@")[0];
        }
    }

    public record LoginRequest(
            @NotBlank(message = "Email không được để trống")
            @Email(message = "Định dạng email không hợp lệ")
            String email,
            @NotBlank(message = "Mật khẩu không được để trống")
            String password,
            String otpCode
    ) {}

    public record Verify2FaRequest(
            @NotBlank(message = "Thiếu mã phiên xác thực 2FA")
            String challengeToken,
            @NotBlank(message = "Vui lòng nhập mã OTP 6 chữ số")
            String otpCode
    ) {}

    public record RefreshRequest(String refreshToken) {}

    public record AdminCreateUserRequest(
            @NotBlank(message = "Họ tên không được để trống") String fullName,
            @NotBlank(message = "Email không được để trống") @Email String email,
            @NotBlank(message = "Mật khẩu không được để trống") @Size(min = 6) String password,
            @NotBlank(message = "Vai trò không được để trống") String role,
            Boolean twoFactorEnabled
    ) {}

    public record AdminUpdateUserRequest(
            String fullName,
            String role,
            Boolean isActive,
            Boolean twoFactorEnabled
    ) {}
}
