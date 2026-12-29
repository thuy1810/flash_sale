package com.efss.nguoidung;

import com.efss.dungchung.VaiTro;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;

/**
 * Đối tượng truyền dữ liệu (DTO) đại diện cho tài khoản người dùng.
 */
public record DuLieuNguoiDung(
        @JsonProperty("id") Long maNguoiDung,
        @JsonProperty("email") String email,
        @JsonProperty("fullName") String hoTen,
        @JsonProperty("name") String tenHienThi,
        @JsonProperty("role") VaiTro vaiTro,
        @JsonProperty("twoFactorEnabled") boolean batXacThucHaiLop,
        @JsonProperty("isActive") boolean dangHoatDong,
        @JsonProperty("failedLoginAttempts") int soLanSaiMatKhau,
        @JsonProperty("lockedUntil") Instant biKhoaDen,
        @JsonProperty("createdAt") Instant thoiDiemTao
) {}
