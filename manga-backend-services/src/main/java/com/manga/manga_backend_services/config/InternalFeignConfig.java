package com.manga.manga_backend_services.config;

import com.manga.manga_backend_services.security.InternalApiSecretFilter;
import feign.RequestInterceptor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class InternalFeignConfig {

    @Bean
    public RequestInterceptor internalSecretFeignInterceptor(
            @Value("${app.internal.secret:mangahub-internal-secret-2026}") String internalSecret
    ) {
        return template -> template.header(InternalApiSecretFilter.HEADER_NAME, internalSecret);
    }
}

