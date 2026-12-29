package com.efss.muahang.internal.dieukhien;

import com.efss.dungchung.ThongTinNguoiDungHienTai;
import com.efss.muahang.internal.dichvu.DichVuMuaHang;
import com.efss.muahang.internal.dulieu.YeuCauMuaHang.YeuCauCapNhatMucGioHang;
import com.efss.muahang.internal.dulieu.YeuCauMuaHang.YeuCauThemVaoGioHang;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Bộ điều khiển REST quản lý giỏ hàng phía máy chủ của khách hàng (/api/cart).
 */
@RestController
@RequestMapping("/api/cart")
@PreAuthorize("hasRole('BUYER')")
public class BoDieuKhienGioHang {
    private final DichVuMuaHang dichVuMuaHang;

    public BoDieuKhienGioHang(DichVuMuaHang dichVuMuaHang) {
        this.dichVuMuaHang = dichVuMuaHang;
    }

    @GetMapping
    public Map<String, Object> layGioHang(@AuthenticationPrincipal ThongTinNguoiDungHienTai nguoiDung) {
        return dichVuMuaHang.layGioHang(nguoiDung.maNguoiDung());
    }

    @PostMapping("/items")
    public Map<String, Object> themMatHang(
            @AuthenticationPrincipal ThongTinNguoiDungHienTai nguoiDung,
            @Valid @RequestBody YeuCauThemVaoGioHang yeuCau
    ) {
        return dichVuMuaHang.themVaoGioHang(nguoiDung.maNguoiDung(), yeuCau);
    }

    @PatchMapping("/items/{itemId}")
    public Map<String, Object> capNhatMatHang(
            @AuthenticationPrincipal ThongTinNguoiDungHienTai nguoiDung,
            @PathVariable("itemId") Long maMucGioHang,
            @Valid @RequestBody YeuCauCapNhatMucGioHang yeuCau
    ) {
        return dichVuMuaHang.capNhatMucGioHang(nguoiDung.maNguoiDung(), maMucGioHang, yeuCau.soLuong());
    }

    @DeleteMapping
    public Map<String, Object> xoaSachGioHang(@AuthenticationPrincipal ThongTinNguoiDungHienTai nguoiDung) {
        return dichVuMuaHang.xoaSachGioHang(nguoiDung.maNguoiDung());
    }
}
