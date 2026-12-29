package com.efss.dungchung;

import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * Bộ lọc xác thực JWT chạy một lần trên mỗi yêu cầu HTTP (phi trạng thái).
 */
@Component
public class BoLocXacThucJwt extends OncePerRequestFilter {
    private final BoTaoMaJwt boTaoMaJwt;

    public BoLocXacThucJwt(BoTaoMaJwt boTaoMaJwt) {
        this.boTaoMaJwt = boTaoMaJwt;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest yeuCau, HttpServletResponse phanHoi, FilterChain chuoiLoc)
            throws ServletException, IOException {
        String tieuDeXacThuc = yeuCau.getHeader("Authorization");
        if (tieuDeXacThuc != null && tieuDeXacThuc.startsWith("Bearer ")) {
            String maToken = tieuDeXacThuc.substring(7).trim();
            try {
                Claims noiDung = boTaoMaJwt.giaiMaToken(maToken);
                if ("ACCESS".equals(noiDung.get("type", String.class))) {
                    Long maNguoiDung = Long.parseLong(noiDung.getSubject());
                    String email = noiDung.get("email", String.class);
                    VaiTro vaiTro = VaiTro.tuChuoi(noiDung.get("role", String.class));
                    String hoTen = noiDung.get("name", String.class);
                    ThongTinNguoiDungHienTai nguoiDungHienTai = new ThongTinNguoiDungHienTai(maNguoiDung, email, vaiTro, hoTen);
                    var chungThuc = new UsernamePasswordAuthenticationToken(
                            nguoiDungHienTai,
                            maToken,
                            List.of(new SimpleGrantedAuthority("ROLE_" + vaiTro.name()))
                    );
                    SecurityContextHolder.getContext().setAuthentication(chungThuc);
                }
            } catch (Exception ignored) {
                SecurityContextHolder.clearContext();
            }
        }
        chuoiLoc.doFilter(yeuCau, phanHoi);
    }
}
