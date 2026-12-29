package com.efss.dungchung;

import java.security.Principal;

/**
 * Thông tin danh tính người dùng đang đăng nhập được trích xuất từ JWT Access Token.
 */
public record ThongTinNguoiDungHienTai(
        Long maNguoiDung,
        String email,
        VaiTro vaiTro,
        String hoTen
) implements Principal {

    @Override
    public String getName() {
        return email;
    }
}
