package com.efss.dungchung;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Cấu hình tài liệu hợp đồng dịch vụ Swagger OpenAPI 3 tại /api/docs.
 */
@Configuration
public class CauHinhOpenApi {
    @Bean
    public OpenAPI taiLieuOpenApiEfss() {
        return new OpenAPI()
                .info(new Info()
                        .title("EFSS — Hệ thống Thương mại Điện tử Flash Sale (API)")
                        .version("2.0.0")
                        .description("Kiến trúc Modular Monolith (Spring Boot 3 + Spring Modulith) áp dụng nguyên lý SOA: 8 mô-đun tiếng Việt, RBAC 5 vai trò, 2FA OTP, Redis Cache, RabbitMQ Outbox, Resilience4j Circuit Breaker."))
                .addSecurityItem(new SecurityRequirement().addList("BearerAuth"))
                .components(new Components()
                        .addSecuritySchemes("BearerAuth",
                                new SecurityScheme()
                                        .type(SecurityScheme.Type.HTTP)
                                        .scheme("bearer")
                                        .bearerFormat("JWT")));
    }
}
