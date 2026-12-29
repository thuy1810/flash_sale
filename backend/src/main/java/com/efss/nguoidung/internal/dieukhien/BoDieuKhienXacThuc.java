package com.efss.nguoidung.internal.dieukhien;

import com.efss.dungchung.ThongTinNguoiDungHienTai;
import com.efss.nguoidung.DuLieuNguoiDung;
import com.efss.nguoidung.internal.dichvu.DichVuNguoiDung;
import com.efss.nguoidung.internal.dulieu.YeuCauXacThuc.*;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.Map;

/**
 * Bộ điều khiển REST xử lý đăng ký, đăng nhập, xác thực 2FA, làm mới phiên và hồ sơ cá nhân.
 */
@RestController
public class BoDieuKhienXacThuc {
    private static final String TEN_COOKIE_LAM_MOI = "efss_refresh_token";
    private final DichVuNguoiDung dichVuNguoiDung;

    public BoDieuKhienXacThuc(DichVuNguoiDung dichVuNguoiDung) {
        this.dichVuNguoiDung = dichVuNguoiDung;
    }

    @PostMapping({"/api/auth/register", "/auth/register"})
    public ResponseEntity<Map<String, Object>> dangKy(
            @Valid @RequestBody YeuCauDangKy yeuCau,
            HttpServletResponse phanHoiHttp
    ) {
        Map<String, Object> noiDung = dichVuNguoiDung.dangKy(yeuCau);
        ganCookieLamMoi(phanHoiHttp, noiDung);
        return ResponseEntity.status(201).body(noiDung);
    }

    @PostMapping({"/api/auth/login", "/auth/login"})
    public ResponseEntity<Map<String, Object>> dangNhap(
            @Valid @RequestBody YeuCauDangNhap yeuCau,
            HttpServletResponse phanHoiHttp
    ) {
        Map<String, Object> noiDung = dichVuNguoiDung.dangNhap(yeuCau);
        ganCookieLamMoi(phanHoiHttp, noiDung);
        return ResponseEntity.ok(noiDung);
    }

    @PostMapping("/api/auth/verify-2fa")
    public ResponseEntity<Map<String, Object>> xacMinhHaiLop(
            @Valid @RequestBody YeuCauXacMinhHaiLop yeuCau,
            HttpServletResponse phanHoiHttp
    ) {
        Map<String, Object> noiDung = dichVuNguoiDung.xacMinhHaiLop(yeuCau);
        ganCookieLamMoi(phanHoiHttp, noiDung);
        return ResponseEntity.ok(noiDung);
    }

    @PostMapping("/api/auth/refresh")
    public ResponseEntity<Map<String, Object>> lamMoiPhien(
            @RequestBody(required = false) YeuCauLamMoiToken yeuCau,
            HttpServletRequest yeuCauHttp,
            HttpServletResponse phanHoiHttp
    ) {
        String maToken = (yeuCau != null && yeuCau.maLamMoi() != null)
                ? yeuCau.maLamMoi()
                : trichXuatCookie(yeuCauHttp, TEN_COOKIE_LAM_MOI);
        Map<String, Object> noiDung = dichVuNguoiDung.lamMoiPhien(maToken);
        ganCookieLamMoi(phanHoiHttp, noiDung);
        return ResponseEntity.ok(noiDung);
    }

    @PostMapping({"/api/auth/logout", "/auth/logout"})
    public ResponseEntity<Map<String, Object>> dangXuat(
            HttpServletRequest yeuCauHttp,
            HttpServletResponse phanHoiHttp
    ) {
        String tieuDeXacThuc = yeuCauHttp.getHeader("Authorization");
        String maTruyCap = (tieuDeXacThuc != null && tieuDeXacThuc.startsWith("Bearer "))
                ? tieuDeXacThuc.substring(7)
                : null;
        String maLamMoi = trichXuatCookie(yeuCauHttp, TEN_COOKIE_LAM_MOI);
        dichVuNguoiDung.dangXuat(maTruyCap, maLamMoi);
        ResponseCookie cookieXoa = ResponseCookie.from(TEN_COOKIE_LAM_MOI, "")
                .httpOnly(true).path("/").maxAge(0).sameSite("Lax").build();
        phanHoiHttp.addHeader(HttpHeaders.SET_COOKIE, cookieXoa.toString());
        return ResponseEntity.ok(Map.of("loggedOut", true));
    }

    @GetMapping({"/api/auth/profile", "/auth/profile"})
    public DuLieuNguoiDung layHoSo(@AuthenticationPrincipal ThongTinNguoiDungHienTai nguoiDungHienTai) {
        return dichVuNguoiDung.layHoSo(nguoiDungHienTai.maNguoiDung());
    }

    private void ganCookieLamMoi(HttpServletResponse phanHoiHttp, Map<String, Object> noiDung) {
        Object maLamMoi = noiDung.get("refreshToken");
        Object thoiHanGiay = noiDung.get("refreshTtlSeconds");
        if (maLamMoi instanceof String chuoiToken && thoiHanGiay instanceof Long soGiay) {
            ResponseCookie cookie = ResponseCookie.from(TEN_COOKIE_LAM_MOI, chuoiToken)
                    .httpOnly(true)
                    .path("/")
                    .maxAge(soGiay)
                    .sameSite("Lax")
                    .build();
            phanHoiHttp.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
        }
    }

    private String trichXuatCookie(HttpServletRequest yeuCauHttp, String tenCookie) {
        if (yeuCauHttp.getCookies() == null) return null;
        return Arrays.stream(yeuCauHttp.getCookies())
                .filter(c -> tenCookie.equals(c.getName()))
                .map(Cookie::getValue)
                .findFirst().orElse(null);
    }
}
