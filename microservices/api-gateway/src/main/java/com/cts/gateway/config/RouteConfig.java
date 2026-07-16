package com.cts.gateway.config;

import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Load-balanced gateway routing.
 *
 * <p>Routes are defined in the Java DSL (rather than YAML) so they are stable
 * across Spring Cloud Gateway property-namespace changes. Each route forwards a
 * path prefix to a Eureka-registered service via {@code lb://}. Path prefixes
 * mirror the monolith controller mappings (see MIGRATION_PLAN.md §7).</p>
 */
@Configuration
public class RouteConfig {

    @Bean
    public RouteLocator gatewayRoutes(RouteLocatorBuilder builder) {
        return builder.routes()
                .route("auth-service", r -> r
                        .path("/api/auth/**", "/api/users/**", "/api/roles/**")
                        .uri("lb://auth-service"))
                .route("training-service", r -> r
                        .path("/api/trainees/**", "/api/trade-courses/**",
                                "/api/batches/**", "/api/enrollments/**")
                        .uri("lb://training-service"))
                .route("assessment-service", r -> r
                        .path("/api/competency-units/**", "/api/competency-results/**",
                                "/api/trade-tests/**", "/api/trade-test-results/**",
                                "/api/reassessments/**", "/api/assessors/**",
                                "/api/certificates/**")
                        .uri("lb://assessment-service"))
                .route("placement-service", r -> r
                        .path("/api/employers/**", "/api/vacancies/**", "/api/placements/**")
                        .uri("lb://placement-service"))
                .route("ojt-stipend-service", r -> r
                        .path("/api/ojt-logs/**", "/api/stipend-disbursements/**")
                        .uri("lb://ojt-stipend-service"))
                .route("platform-service", r -> r
                        .path("/api/notifications/**", "/api/audit-logs/**", "/api/dashboard/**")
                        .uri("lb://platform-service"))
                .build();
    }
}