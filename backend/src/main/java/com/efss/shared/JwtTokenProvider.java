package com.efss.shared;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class JwtTokenProvider {
    private final SecretKey key;
    private final long accessExpirationMs;
    private final long refreshBuyerMs;
    private final long refreshStaffMs;
    private final Set<String> revokedJtis = ConcurrentHashMap.newKeySet();

    public JwtTokenProvider(
            @Value("${efss.jwt.secret}") String secret,
            @Value("${efss.jwt.access-expiration-ms:900000}") long accessExpirationMs,
            @Value("${efss.jwt.refresh-buyer-ms:2592000000}") long refreshBuyerMs,
            @Value("${efss.jwt.refresh-staff-ms:604800000}") long refreshStaffMs
    ) {
        byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            bytes = (secret + "00000000000000000000000000000000").substring(0, 32).getBytes(StandardCharsets.UTF_8);
        }
        this.key = Keys.hmacShaKeyFor(bytes);
        this.accessExpirationMs = accessExpirationMs;
        this.refreshBuyerMs = refreshBuyerMs;
        this.refreshStaffMs = refreshStaffMs;
    }

    public String generateAccessToken(Long userId, String email, Role role, String fullName) {
        Date now = new Date();
        return Jwts.builder()
                .id(UUID.randomUUID().toString())
                .subject(String.valueOf(userId))
                .claim("email", email)
                .claim("role", role.name())
                .claim("name", fullName)
                .claim("type", "ACCESS")
                .issuedAt(now)
                .expiration(new Date(now.getTime() + accessExpirationMs))
                .signWith(key)
                .compact();
    }

    public String generateRefreshToken(Long userId, String email, Role role, String fullName) {
        Date now = new Date();
        long ttl = role.isStaff() ? refreshStaffMs : refreshBuyerMs;
        return Jwts.builder()
                .id(UUID.randomUUID().toString())
                .subject(String.valueOf(userId))
                .claim("email", email)
                .claim("role", role.name())
                .claim("name", fullName)
                .claim("type", "REFRESH")
                .issuedAt(now)
                .expiration(new Date(now.getTime() + ttl))
                .signWith(key)
                .compact();
    }

    public Claims parseToken(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
        if (claims.getId() != null && revokedJtis.contains(claims.getId())) {
            throw EfssException.unauthorized("Phiên đăng nhập đã bị thu hồi");
        }
        return claims;
    }

    public void revokeToken(String token) {
        try {
            Claims claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
            if (claims.getId() != null) {
                revokedJtis.add(claims.getId());
            }
        } catch (Exception ignored) {
        }
    }

    public long getRefreshTtlSeconds(Role role) {
        return (role.isStaff() ? refreshStaffMs : refreshBuyerMs) / 1000L;
    }
}
