package com.efss.dungchung;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Instant;
import java.util.Map;

/**
 * Bộ lọc chặn bot săn hàng Flash Sale: trả mã HTTP 429 kèm cờ yêu cầu xác minh CAPTCHA khi vượt tần suất.
 */
@Component
public class BoLocGioiHanTanSuat extends OncePerRequestFilter {
    private final DichVuGioiHanTanSuat dichVuGioiHanTanSuat;
    private final DichVuCaptcha dichVuCaptcha;
    private final ObjectMapper boChuyenDoiJson;

    public BoLocGioiHanTanSuat(
            DichVuGioiHanTanSuat dichVuGioiHanTanSuat,
            DichVuCaptcha dichVuCaptcha,
            ObjectMapper boChuyenDoiJson
    ) {
        this.dichVuGioiHanTanSuat = dichVuGioiHanTanSuat;
        this.dichVuCaptcha = dichVuCaptcha;
        this.boChuyenDoiJson = boChuyenDoiJson;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest yeuCau, HttpServletResponse phanHoi, FilterChain chuoiLoc)
            throws ServletException, IOException {
        String duongDan = yeuCau.getRequestURI();
        boolean laYeuCauMuaHang = "POST".equalsIgnoreCase(yeuCau.getMethod())
                && ("/api/purchase/buy-now".equals(duongDan)
                || "/api/purchase/checkout-cart".equals(duongDan)
                || "/reservations".equals(duongDan)
                || "/api/reservations".equals(duongDan));

        if (!laYeuCauMuaHang) {
            chuoiLoc.doFilter(yeuCau, phanHoi);
            return;
        }

        // Cho phép đi qua nếu người dùng đã giải đúng thử thách CAPTCHA
        String maCaptcha = yeuCau.getHeader("X-Captcha-Token");
        String dapAnCaptcha = yeuCau.getHeader("X-Captcha-Answer");
        if (maCaptcha != null && dichVuCaptcha.xacMinh(maCaptcha, dapAnCaptcha)) {
            chuoiLoc.doFilter(yeuCau, phanHoi);
            return;
        }

        String diaChiIp = trichXuatIp(yeuCau);
        if (!dichVuGioiHanTanSuat.choPhepTheoIp(diaChiIp)) {
            tuChoi429(phanHoi, "Tần suất gửi yêu cầu từ IP này quá nhanh (>20 req/s). Vui lòng xác minh CAPTCHA.");
            return;
        }

        Authentication chungThuc = SecurityContextHolder.getContext().getAuthentication();
        if (chungThuc != null && chungThuc.getPrincipal() instanceof ThongTinNguoiDungHienTai nguoiDung) {
            if (!dichVuGioiHanTanSuat.choPhepTheoNguoiDung(nguoiDung.maNguoiDung())) {
                tuChoi429(phanHoi, "Tài khoản thao tác quá nhanh (>5 req/s). Vui lòng xác minh CAPTCHA để tiếp tục.");
                return;
            }
        }

        chuoiLoc.doFilter(yeuCau, phanHoi);
    }

    private String trichXuatIp(HttpServletRequest yeuCau) {
        String chuyenTiep = yeuCau.getHeader("X-Forwarded-For");
        if (chuyenTiep != null && !chuyenTiep.isBlank()) {
            return chuyenTiep.split(",")[0].trim();
        }
        return yeuCau.getRemoteAddr();
    }

    private void tuChoi429(HttpServletResponse phanHoi, String thongDiep) throws IOException {
        phanHoi.setStatus(429);
        phanHoi.setContentType(MediaType.APPLICATION_JSON_VALUE);
        phanHoi.setCharacterEncoding("UTF-8");
        Map<String, Object> noiDung = Map.of(
                "statusCode", 429,
                "error", "Too Many Requests",
                "code", "RATE_LIMIT_EXCEEDED",
                "message", thongDiep,
                "requireCaptcha", true,
                "timestamp", Instant.now().toString()
        );
        boChuyenDoiJson.writeValue(phanHoi.getWriter(), noiDung);
    }
}
