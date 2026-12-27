package com.efss.shared;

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

@Component
public class RateLimitFilter extends OncePerRequestFilter {
    private final RateLimitService rateLimitService;
    private final CaptchaService captchaService;
    private final ObjectMapper objectMapper;

    public RateLimitFilter(RateLimitService rateLimitService, CaptchaService captchaService, ObjectMapper objectMapper) {
        this.rateLimitService = rateLimitService;
        this.captchaService = captchaService;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String path = request.getRequestURI();
        boolean isPurchaseWrite = "POST".equalsIgnoreCase(request.getMethod())
                && ("/api/purchase/buy-now".equals(path)
                || "/api/purchase/checkout-cart".equals(path)
                || "/reservations".equals(path)
                || "/api/reservations".equals(path));

        if (!isPurchaseWrite) {
            filterChain.doFilter(request, response);
            return;
        }

        // Bypass if user solved CAPTCHA challenge
        String captchaToken = request.getHeader("X-Captcha-Token");
        String captchaAnswer = request.getHeader("X-Captcha-Answer");
        if (captchaToken != null && captchaService.verify(captchaToken, captchaAnswer)) {
            filterChain.doFilter(request, response);
            return;
        }

        String clientIp = extractIp(request);
        if (!rateLimitService.isAllowedForIp(clientIp)) {
            reject429(response, "Tần suất gửi yêu cầu từ IP này quá nhanh (>20 req/s). Vui lòng xác minh CAPTCHA.");
            return;
        }

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof EfssPrincipal principal) {
            if (!rateLimitService.isAllowedForUser(principal.userId())) {
                reject429(response, "Tài khoản thao tác quá nhanh (>5 req/s). Vui lòng xác minh CAPTCHA để tiếp tục.");
                return;
            }
        }

        filterChain.doFilter(request, response);
    }

    private String extractIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    private void reject429(HttpServletResponse response, String message) throws IOException {
        response.setStatus(429);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        Map<String, Object> body = Map.of(
                "statusCode", 429,
                "error", "Too Many Requests",
                "code", "RATE_LIMIT_EXCEEDED",
                "message", message,
                "requireCaptcha", true,
                "timestamp", Instant.now().toString()
        );
        objectMapper.writeValue(response.getWriter(), body);
    }
}
