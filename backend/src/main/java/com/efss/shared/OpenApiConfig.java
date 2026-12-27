package com.efss.shared;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {
    @Bean
    public OpenAPI efssOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("EFSS — E-commerce Flash Sale System API")
                        .version("2.0.0")
                        .description("Modular Monolith (Spring Boot 3 + Spring Modulith) with SOA principles, 5-role RBAC, 2FA, Redis Cache, RabbitMQ Outbox, Resilience4j Circuit Breaker."))
                .addSecurityItem(new SecurityRequirement().addList("BearerAuth"))
                .components(new Components()
                        .addSecuritySchemes("BearerAuth",
                                new SecurityScheme()
                                        .type(SecurityScheme.Type.HTTP)
                                        .scheme("bearer")
                                        .bearerFormat("JWT")));
    }
}
