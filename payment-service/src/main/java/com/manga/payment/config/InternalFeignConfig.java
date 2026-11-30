package com.manga.payment.config;

import feign.RequestInterceptor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class InternalFeignConfig {

    public static final String INTERNAL_SECRET_HEADER = "X-Internal-Secret";

    @Bean
    public RequestInterceptor internalSecretFeignInterceptor(
            @Value("${app.internal.secret:mangahub-internal-secret-2026}") String internalSecret
    ) {
        return template -> template.header(INTERNAL_SECRET_HEADER, internalSecret);
    }
}

