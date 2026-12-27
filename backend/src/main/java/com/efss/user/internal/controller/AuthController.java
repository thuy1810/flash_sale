package com.efss.user.internal.controller;

import com.efss.shared.EfssPrincipal;
import com.efss.user.UserDto;
import com.efss.user.internal.dto.AuthDtos.*;
import com.efss.user.internal.service.UserService;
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

@RestController
public class AuthController {
    private static final String REFRESH_COOKIE = "efss_refresh_token";
    private final UserService userService;

    public AuthController(UserService userService) {
        this.userService = userService;
    }

    @PostMapping({"/api/auth/register", "/auth/register"})
    public ResponseEntity<Map<String, Object>> register(@Valid @RequestBody RegisterRequest req, HttpServletResponse res) {
        Map<String, Object> body = userService.register(req);
        attachRefreshCookie(res, body);
        return ResponseEntity.status(201).body(body);
    }

    @PostMapping({"/api/auth/login", "/auth/login"})
    public ResponseEntity<Map<String, Object>> login(@Valid @RequestBody LoginRequest req, HttpServletResponse res) {
        Map<String, Object> body = userService.login(req);
        attachRefreshCookie(res, body);
        return ResponseEntity.ok(body);
    }

    @PostMapping("/api/auth/verify-2fa")
    public ResponseEntity<Map<String, Object>> verify2Fa(@Valid @RequestBody Verify2FaRequest req, HttpServletResponse res) {
        Map<String, Object> body = userService.verify2Fa(req);
        attachRefreshCookie(res, body);
        return ResponseEntity.ok(body);
    }

    @PostMapping("/api/auth/refresh")
    public ResponseEntity<Map<String, Object>> refresh(
            @RequestBody(required = false) RefreshRequest req,
            HttpServletRequest httpReq,
            HttpServletResponse res
    ) {
        String token = (req != null && req.refreshToken() != null) ? req.refreshToken() : extractCookie(httpReq, REFRESH_COOKIE);
        Map<String, Object> body = userService.refresh(token);
        attachRefreshCookie(res, body);
        return ResponseEntity.ok(body);
    }

    @PostMapping({"/api/auth/logout", "/auth/logout"})
    public ResponseEntity<Map<String, Object>> logout(HttpServletRequest req, HttpServletResponse res) {
        String auth = req.getHeader("Authorization");
        String access = (auth != null && auth.startsWith("Bearer ")) ? auth.substring(7) : null;
        String refresh = extractCookie(req, REFRESH_COOKIE);
        userService.logout(access, refresh);
        ResponseCookie clear = ResponseCookie.from(REFRESH_COOKIE, "")
                .httpOnly(true).path("/").maxAge(0).sameSite("Lax").build();
        res.addHeader(HttpHeaders.SET_COOKIE, clear.toString());
        return ResponseEntity.ok(Map.of("loggedOut", true));
    }

    @GetMapping({"/api/auth/profile", "/auth/profile"})
    public UserDto profile(@AuthenticationPrincipal EfssPrincipal principal) {
        return userService.getProfile(principal.userId());
    }

    private void attachRefreshCookie(HttpServletResponse res, Map<String, Object> body) {
        Object refreshToken = body.get("refreshToken");
        Object ttl = body.get("refreshTtlSeconds");
        if (refreshToken instanceof String rt && ttl instanceof Long seconds) {
            ResponseCookie cookie = ResponseCookie.from(REFRESH_COOKIE, rt)
                    .httpOnly(true)
                    .path("/")
                    .maxAge(seconds)
                    .sameSite("Lax")
                    .build();
            res.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
        }
    }

    private String extractCookie(HttpServletRequest req, String name) {
        if (req.getCookies() == null) return null;
        return Arrays.stream(req.getCookies())
                .filter(c -> name.equals(c.getName()))
                .map(Cookie::getValue)
                .findFirst().orElse(null);
    }
}
