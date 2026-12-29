package com.efss.dungchung;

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

/**
 * Bộ tạo, xác thực và thu hồi mã JWT (Access Token 15 phút + Refresh Token).
 */
@Component
public class BoTaoMaJwt {
    private final SecretKey khoaBiMat;
    private final long thoiHanTruyCapMs;
    private final long thoiHanLamMoiKhachMs;
    private final long thoiHanLamMoiNhanVienMs;
    private final Set<String> danhSachMaDaThuHoi = ConcurrentHashMap.newKeySet();

    public BoTaoMaJwt(
            @Value("${efss.jwt.secret}") String chuoiBiMat,
            @Value("${efss.jwt.access-expiration-ms:900000}") long thoiHanTruyCapMs,
            @Value("${efss.jwt.refresh-buyer-ms:2592000000}") long thoiHanLamMoiKhachMs,
            @Value("${efss.jwt.refresh-staff-ms:604800000}") long thoiHanLamMoiNhanVienMs
    ) {
        byte[] mangByte = chuoiBiMat.getBytes(StandardCharsets.UTF_8);
        if (mangByte.length < 32) {
            mangByte = (chuoiBiMat + "00000000000000000000000000000000").substring(0, 32).getBytes(StandardCharsets.UTF_8);
        }
        this.khoaBiMat = Keys.hmacShaKeyFor(mangByte);
        this.thoiHanTruyCapMs = thoiHanTruyCapMs;
        this.thoiHanLamMoiKhachMs = thoiHanLamMoiKhachMs;
        this.thoiHanLamMoiNhanVienMs = thoiHanLamMoiNhanVienMs;
    }

    public String taoMaTruyCap(Long maNguoiDung, String email, VaiTro vaiTro, String hoTen) {
        Date hienTai = new Date();
        return Jwts.builder()
                .id(UUID.randomUUID().toString())
                .subject(String.valueOf(maNguoiDung))
                .claim("email", email)
                .claim("role", vaiTro.name())
                .claim("name", hoTen)
                .claim("type", "ACCESS")
                .issuedAt(hienTai)
                .expiration(new Date(hienTai.getTime() + thoiHanTruyCapMs))
                .signWith(khoaBiMat)
                .compact();
    }

    public String taoMaLamMoi(Long maNguoiDung, String email, VaiTro vaiTro, String hoTen) {
        Date hienTai = new Date();
        long thoiHan = vaiTro.laNhanVien() ? thoiHanLamMoiNhanVienMs : thoiHanLamMoiKhachMs;
        return Jwts.builder()
                .id(UUID.randomUUID().toString())
                .subject(String.valueOf(maNguoiDung))
                .claim("email", email)
                .claim("role", vaiTro.name())
                .claim("name", hoTen)
                .claim("type", "REFRESH")
                .issuedAt(hienTai)
                .expiration(new Date(hienTai.getTime() + thoiHan))
                .signWith(khoaBiMat)
                .compact();
    }

    public Claims giaiMaToken(String maToken) {
        Claims noiDung = Jwts.parser()
                .verifyWith(khoaBiMat)
                .build()
                .parseSignedClaims(maToken)
                .getPayload();
        if (noiDung.getId() != null && danhSachMaDaThuHoi.contains(noiDung.getId())) {
            throw NgoaiLeEfss.chuaDangNhap("Phiên đăng nhập đã bị thu hồi");
        }
        return noiDung;
    }

    public void thuHoiToken(String maToken) {
        try {
            Claims noiDung = Jwts.parser().verifyWith(khoaBiMat).build().parseSignedClaims(maToken).getPayload();
            if (noiDung.getId() != null) {
                danhSachMaDaThuHoi.add(noiDung.getId());
            }
        } catch (Exception ignored) {
        }
    }

    public long layThoiHanLamMoiGiay(VaiTro vaiTro) {
        return (vaiTro.laNhanVien() ? thoiHanLamMoiNhanVienMs : thoiHanLamMoiKhachMs) / 1000L;
    }
}
