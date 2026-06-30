package com.orderflow.gateway.filter;

import com.orderflow.gateway.security.JwtValidator;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.List;

/**
 * Edge authentication. For every non-public path:
 *   1. Require a valid Bearer access token (else 401).
 *   2. Strip any client-supplied X-User-Id header (anti-spoofing).
 *   3. Inject the trusted X-User-Id from the verified token for downstream services.
 *
 * Downstream services therefore trust X-User-Id because only the gateway can set it.
 */
@Component
public class JwtAuthGlobalFilter implements GlobalFilter, Ordered {

    public static final String USER_HEADER = "X-User-Id";

    private final JwtValidator jwtValidator;
    private final List<String> publicPaths;

    public JwtAuthGlobalFilter(JwtValidator jwtValidator, Environment env) {
        this.jwtValidator = jwtValidator;
        this.publicPaths = env.getProperty("gateway.public-paths", List.class,
                List.of("/api/auth/", "/actuator/"));
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String path = exchange.getRequest().getURI().getPath();

        // Always remove any inbound X-User-Id so a client cannot impersonate a user.
        ServerHttpRequest sanitized = exchange.getRequest().mutate()
                .headers(h -> h.remove(USER_HEADER))
                .build();

        if (isPublic(path)) {
            return chain.filter(exchange.mutate().request(sanitized).build());
        }

        String auth = sanitized.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (auth == null || !auth.startsWith("Bearer ")) {
            return unauthorized(exchange, "Missing bearer token");
        }

        String userId = jwtValidator.validateAndGetUserId(auth.substring(7));
        if (userId == null) {
            return unauthorized(exchange, "Invalid or expired token");
        }

        ServerHttpRequest mutated = sanitized.mutate()
                .header(USER_HEADER, userId)
                .build();
        return chain.filter(exchange.mutate().request(mutated).build());
    }

    private boolean isPublic(String path) {
        return publicPaths.stream().anyMatch(path::startsWith);
    }

    private Mono<Void> unauthorized(ServerWebExchange exchange, String reason) {
        exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
        exchange.getResponse().getHeaders().add("X-Auth-Error", reason);
        return exchange.getResponse().setComplete();
    }

    // Run before routing/rate-limit so unauthenticated requests are rejected early.
    @Override
    public int getOrder() {
        return -100;
    }
}
