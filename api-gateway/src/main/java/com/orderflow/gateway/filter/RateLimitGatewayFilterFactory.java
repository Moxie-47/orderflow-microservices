package com.orderflow.gateway.filter;

import com.orderflow.gateway.security.JwtValidator;
import lombok.Data;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.filter.factory.AbstractGatewayFilterFactory;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.List;

/**
 * Per-route rate limiter backed by Redis using an atomic Lua fixed-window counter.
 *
 * Config (from application.yml):
 *   keyType:       IP  -> limit by client IP (use for unauthenticated endpoints like login)
 *                  USER -> limit by authenticated user (X-User-Id set by JwtAuthGlobalFilter)
 *   limit:         max requests allowed per window
 *   windowSeconds: window length
 *
 * On limit exceeded -> HTTP 429 with Retry-After and X-RateLimit headers.
 */
@Component
public class RateLimitGatewayFilterFactory
        extends AbstractGatewayFilterFactory<RateLimitGatewayFilterFactory.Config> {

    private final ReactiveStringRedisTemplate redis;
    private final RedisScript<List> script;

    @SuppressWarnings("rawtypes")
    public RateLimitGatewayFilterFactory(ReactiveStringRedisTemplate redis,
                                         RedisScript<List> rateLimitScript) {
        super(Config.class);
        this.redis = redis;
        this.script = rateLimitScript;
    }

    @Override
    public List<String> shortcutFieldOrder() {
        return List.of("keyType", "limit", "windowSeconds");
    }

    @Override
    public GatewayFilter apply(Config config) {
        return (exchange, chain) -> {
            String routeId = exchange.getAttributeOrDefault(
                    org.springframework.cloud.gateway.support.ServerWebExchangeUtils.GATEWAY_PREDICATE_MATCHED_PATH_ROUTE_ID_ATTR,
                    "route");
            String identity = resolveIdentity(exchange, config.getKeyType());

            // Fixed window: bucket by floor(now / window)
            long windowId = Instant.now().getEpochSecond() / config.getWindowSeconds();
            String key = "rl:" + routeId + ":" + config.getKeyType() + ":" + identity + ":" + windowId;

            return redis.execute(script, List.of(key),
                            List.of(String.valueOf(config.getLimit()),
                                    String.valueOf(config.getWindowSeconds())))
                    .next()
                    .flatMap(result -> {
                        @SuppressWarnings("unchecked")
                        List<Long> res = (List<Long>) result;
                        long allowed = res.get(0);
                        long current = res.get(1);
                        long remaining = Math.max(0, config.getLimit() - current);

                        exchange.getResponse().getHeaders()
                                .add("X-RateLimit-Limit", String.valueOf(config.getLimit()));
                        exchange.getResponse().getHeaders()
                                .add("X-RateLimit-Remaining", String.valueOf(remaining));

                        if (allowed == 0) {
                            exchange.getResponse().setStatusCode(HttpStatus.TOO_MANY_REQUESTS);
                            exchange.getResponse().getHeaders()
                                    .add("Retry-After", String.valueOf(config.getWindowSeconds()));
                            return exchange.getResponse().setComplete();
                        }
                        return chain.filter(exchange);
                    })
                    // Fail-open: if Redis is unavailable, do not block traffic.
                    .onErrorResume(e -> chain.filter(exchange));
        };
    }

    private String resolveIdentity(ServerWebExchange exchange, String keyType) {
        if ("USER".equalsIgnoreCase(keyType)) {
            String userId = exchange.getRequest().getHeaders()
                    .getFirst(JwtAuthGlobalFilter.USER_HEADER);
            if (userId != null) return userId;
        }
        // IP fallback (and default for unauthenticated routes)
        var remote = exchange.getRequest().getRemoteAddress();
        return remote != null ? remote.getAddress().getHostAddress() : "unknown";
    }

    @Data
    public static class Config {
        private String keyType = "IP";
        private int limit = 60;
        private int windowSeconds = 60;
    }
}
