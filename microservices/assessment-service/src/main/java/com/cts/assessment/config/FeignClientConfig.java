package com.cts.assessment.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import feign.RequestInterceptor;
import jakarta.servlet.http.HttpServletRequest;

/**
 * Propagates the caller's {@code Authorization} (JWT) header on outbound Feign calls so that
 * downstream services (training/auth/platform) can re-validate the token and enforce their own
 * role checks (MIGRATION_PLAN.md §6, §10). Applied globally to every {@code @FeignClient}.
 */
@Configuration
public class FeignClientConfig {

    @Bean
    RequestInterceptor authForwardingInterceptor() {
        return template -> {
            ServletRequestAttributes attrs =
                    (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attrs != null) {
                HttpServletRequest request = attrs.getRequest();
                String authHeader = request.getHeader("Authorization");
                if (authHeader != null && !authHeader.isBlank()) {
                    template.header("Authorization", authHeader);
                }
            }
        };
    }
}