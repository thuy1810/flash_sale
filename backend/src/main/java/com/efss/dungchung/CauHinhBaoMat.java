package com.efss.dungchung;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.Arrays;
import java.util.List;

/**
 * Cấu hình bảo mật Spring Security 6: xác thực phi trạng thái JWT, phân quyền RBAC 5 vai trò và CORS.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class CauHinhBaoMat {

    private final BoLocXacThucJwt boLocXacThucJwt;
    private final BoLocGioiHanTanSuat boLocGioiHanTanSuat;
    private final String nguonChoPhep;

    public CauHinhBaoMat(
            BoLocXacThucJwt boLocXacThucJwt,
            BoLocGioiHanTanSuat boLocGioiHanTanSuat,
            @Value("${efss.cors.allowed-origins:http://localhost:3000}") String nguonChoPhep
    ) {
        this.boLocXacThucJwt = boLocXacThucJwt;
        this.boLocGioiHanTanSuat = boLocGioiHanTanSuat;
        this.nguonChoPhep = nguonChoPhep;
    }

    @Bean
    public PasswordEncoder boMaHoaMatKhau() {
        return new BCryptPasswordEncoder(10);
    }

    @Bean
    public SecurityFilterChain chuoiLocBaoMat(HttpSecurity baoMatHttp) throws Exception {
        baoMatHttp
                .cors(cors -> cors.configurationSource(nguonCauHinhCors()))
                .csrf(csrf -> csrf.disable())
                .sessionManagement(phien -> phien.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(ngoaiLe -> ngoaiLe
                        .authenticationEntryPoint((yeuCau, phanHoi, loi) -> {
                            phanHoi.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                            phanHoi.setContentType(MediaType.APPLICATION_JSON_VALUE);
                            phanHoi.setCharacterEncoding("UTF-8");
                            phanHoi.getWriter().write("{\"statusCode\":401,\"code\":\"UNAUTHORIZED\",\"message\":\"Vui lòng đăng nhập để tiếp tục\"}");
                        })
                        .accessDeniedHandler((yeuCau, phanHoi, loi) -> {
                            phanHoi.setStatus(HttpServletResponse.SC_FORBIDDEN);
                            phanHoi.setContentType(MediaType.APPLICATION_JSON_VALUE);
                            phanHoi.setCharacterEncoding("UTF-8");
                            phanHoi.getWriter().write("{\"statusCode\":403,\"code\":\"FORBIDDEN\",\"message\":\"Bạn không có quyền truy cập chức năng này\"}");
                        })
                )
                .authorizeHttpRequests(quyen -> quyen
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers(
                                "/api/auth/login", "/auth/login",
                                "/api/auth/register", "/auth/register",
                                "/api/auth/verify-2fa",
                                "/api/auth/refresh",
                                "/api/auth/captcha",
                                "/api/system/server-time",
                                "/api/payments/webhook",
                                "/api/docs", "/api/docs/**", "/api/v3/api-docs/**", "/api/swagger-ui/**", "/swagger-ui/**", "/swagger-ui.html",
                                "/actuator/health", "/actuator/info", "/actuator/prometheus", "/actuator/metrics/**",
                                "/ws/**"
                        ).permitAll()
                        .requestMatchers(HttpMethod.GET,
                                "/api/products/**", "/products/**",
                                "/api/campaigns/**", "/campaigns/**"
                        ).permitAll()
                        // Chặn chặt vai trò BUYER truy cập nhóm đường dẫn quản trị và báo cáo
                        .requestMatchers("/admin/**", "/api/admin/**", "/api/reporting/**")
                        .hasAnyRole("ADMIN", "MERCHANDISER", "SALES_SUPPORT", "OPERATIONS")
                        .anyRequest().authenticated()
                )
                .addFilterBefore(boLocXacThucJwt, UsernamePasswordAuthenticationFilter.class)
                .addFilterAfter(boLocGioiHanTanSuat, BoLocXacThucJwt.class);

        return baoMatHttp.build();
    }

    @Bean
    public CorsConfigurationSource nguonCauHinhCors() {
        CorsConfiguration cauHinh = new CorsConfiguration();
        List<String> danhSachNguon = Arrays.stream(nguonChoPhep.split(",")).map(String::trim).toList();
        cauHinh.setAllowedOrigins(danhSachNguon);
        cauHinh.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        cauHinh.setAllowedHeaders(List.of("*"));
        cauHinh.setExposedHeaders(List.of("X-Cache", "Content-Disposition"));
        cauHinh.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource nguon = new UrlBasedCorsConfigurationSource();
        nguon.registerCorsConfiguration("/**", cauHinh);
        return nguon;
    }
}
