package com.orderflow.gateway.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.script.RedisScript;

import java.util.List;

@Configuration
public class RateLimitConfig {

    // Returns {allowed, currentCount} as a List<Long>
    @Bean
    @SuppressWarnings({"rawtypes", "unchecked"})
    public RedisScript<List> rateLimitScript() {
        RedisScript script = RedisScript.of(
                new ClassPathResource("rate_limit.lua"), List.class);
        return script;
    }
}
