package com.manga.manga_backend_services.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class OpenApiConfig {

    @Value("${app.gateway-url:http://localhost:8080}")
    private String gatewayUrl;

    @Bean
    public OpenAPI mangaHubOpenAPI() {
        final String bearerSchemeName = "bearerAuth";
        return new OpenAPI()
                .info(new Info()
                        .title("MangaHub API — 5 Microservices")
                        .version("v1.0")
                        .description("Tài liệu REST API hệ thống đọc truyện tranh trực tuyến đa nguồn MangaHub (truy cập qua Spring Cloud API Gateway)."))
                .servers(List.of(
                        new Server().url(gatewayUrl).description("MangaHub API Gateway (Port 8080)")
                ))
                .addSecurityItem(new SecurityRequirement().addList(bearerSchemeName))
                .components(new Components().addSecuritySchemes(
                        bearerSchemeName,
                        new SecurityScheme()
                                .name(bearerSchemeName)
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                ));
    }
}

