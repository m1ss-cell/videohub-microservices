package com.videohub.gateway.filter;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * Reactive Redis rate limiter for captcha, login, and analytics/ad reporting endpoints.
 */
@Component
public class GatewayRateLimitFilter implements GlobalFilter, Ordered {
    private static final Logger LOGGER = LoggerFactory.getLogger(GatewayRateLimitFilter.class);
    private static final byte[] TOO_MANY_JSON = "{\"code\":1,\"message\":\"请求过于频繁，请稍后重试\",\"data\":null}"
            .getBytes(StandardCharsets.UTF_8);

    private final ReactiveStringRedisTemplate redisTemplate;
    private final boolean enabled;
    private final long captchaPerMinute;
    private final long loginPerMinute;
    private final long reportPerMinute;

    public GatewayRateLimitFilter(
            ReactiveStringRedisTemplate redisTemplate,
            @Value("${videohub.gateway.rate-limit.enabled:true}") boolean enabled,
            @Value("${videohub.gateway.rate-limit.captcha-per-minute:20}") long captchaPerMinute,
            @Value("${videohub.gateway.rate-limit.login-per-minute:15}") long loginPerMinute,
            @Value("${videohub.gateway.rate-limit.report-per-minute:120}") long reportPerMinute) {
        this.redisTemplate = redisTemplate;
        this.enabled = enabled;
        this.captchaPerMinute = captchaPerMinute;
        this.loginPerMinute = loginPerMinute;
        this.reportPerMinute = reportPerMinute;
    }

    @Override
    public int getOrder() {
        return -100;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        if (!enabled) {
            return chain.filter(exchange);
        }
        String path = exchange.getRequest().getURI().getPath();
        String bucket = null;
        long limit = 0;

        if ("/api/user/captcha".equals(path)) {
            bucket = "captcha";
            limit = captchaPerMinute;
        } else if ("/api/user/login".equals(path)) {
            bucket = "login";
            limit = loginPerMinute;
        } else if ("/api/analytics/video/view".equals(path)
                || "/api/analytics/video/watch-progress".equals(path)
                || "/api/video/increaseViewCount".equals(path)
                || "/api/advertisement/impression".equals(path)
                || "/api/advertisement/click".equals(path)) {
            bucket = "report";
            limit = reportPerMinute;
        }

        if (bucket == null || limit <= 0) {
            return chain.filter(exchange);
        }

        String clientIp = resolveClientIp(exchange);
        String key = "videohub:gw:rl:" + bucket + ":" + clientIp;
        final long maxAllowed = limit;

        return redisTemplate.opsForValue().increment(key)
                .flatMap(count -> {
                    Mono<Boolean> expireMono = (count != null && count == 1L)
                            ? redisTemplate.expire(key, Duration.ofSeconds(60))
                            : Mono.just(true);
                    return expireMono.thenReturn(count == null ? 0L : count);
                })
                .onErrorResume(err -> {
                    LOGGER.warn("Redis rate limiter unavailable for {}: {}", key, err.getMessage());
                    return Mono.just(0L);
                })
                .flatMap(count -> {
                    if (count > maxAllowed) {
                        var response = exchange.getResponse();
                        response.setStatusCode(HttpStatus.TOO_MANY_REQUESTS);
                        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
                        DataBuffer buffer = response.bufferFactory().wrap(TOO_MANY_JSON);
                        return response.writeWith(Mono.just(buffer));
                    }
                    return chain.filter(exchange);
                });
    }

    private static String resolveClientIp(ServerWebExchange exchange) {
        String forwarded = exchange.getRequest().getHeaders().getFirst("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        InetSocketAddress remote = exchange.getRequest().getRemoteAddress();
        return remote != null && remote.getAddress() != null ? remote.getAddress().getHostAddress() : "unknown";
    }
}
