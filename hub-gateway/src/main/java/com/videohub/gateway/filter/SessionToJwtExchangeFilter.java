package com.videohub.gateway.filter;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.support.ServerWebExchangeUtils;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpCookie;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/**
 * Strips any client-supplied identity headers and, when a VIDEOHUB_SESSION cookie is present
 * for a downstream microservice, exchanges it with hub-user for a short-lived audience-scoped JWT.
 */
@Component
public class SessionToJwtExchangeFilter implements GlobalFilter, Ordered {
    private static final Logger LOGGER = LoggerFactory.getLogger(SessionToJwtExchangeFilter.class);
    private static final String SESSION_COOKIE = "VIDEOHUB_SESSION";
    private static final String INTERNAL_TOKEN_HEADER = "X-Internal-Token";
    private static final List<String> UNTRUSTED_HEADERS = List.of(
            HttpHeaders.AUTHORIZATION,
            INTERNAL_TOKEN_HEADER,
            "X-User-Id",
            "X-User-Role",
            "X-Auth-User",
            "X-Forwarded-User"
    );

    private final WebClient webClient;
    private final ObjectMapper objectMapper;
    private final String internalSecret;

    public SessionToJwtExchangeFilter(
            WebClient.Builder webClientBuilder,
            ObjectMapper objectMapper,
            @Value("${videohub.internal.user-service-url:http://127.0.0.1:8081}") String userServiceUrl,
            @Value("${videohub.internal.shared-secret}") String internalSecret) {
        this.webClient = webClientBuilder.baseUrl(userServiceUrl).build();
        this.objectMapper = objectMapper;
        this.internalSecret = internalSecret;
    }

    @Override
    public int getOrder() {
        return -50;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String path = exchange.getRequest().getURI().getPath();
        // Block external access to internal paths even if misconfigured.
        if (path != null && (path.startsWith("/internal/") || path.startsWith("/api/internal/"))) {
            exchange.getResponse().setStatusCode(HttpStatus.NOT_FOUND);
            return exchange.getResponse().setComplete();
        }

        // Always strip client-supplied identity headers first.
        ServerHttpRequest sanitizedRequest = exchange.getRequest().mutate()
                .headers(headers -> UNTRUSTED_HEADERS.forEach(headers::remove))
                .build();
        ServerWebExchange sanitizedExchange = exchange.mutate().request(sanitizedRequest).build();

        Route route = exchange.getAttribute(ServerWebExchangeUtils.GATEWAY_ROUTE_ATTR);
        String targetService = (route != null && route.getUri() != null) ? route.getUri().getHost() : null;

        // Requests routed to hub-user keep their session cookie and CSRF header directly.
        if (targetService == null || "hub-user".equals(targetService)) {
            return chain.filter(sanitizedExchange);
        }

        HttpCookie sessionCookie = sanitizedRequest.getCookies().getFirst(SESSION_COOKIE);
        if (sessionCookie == null || sessionCookie.getValue().isBlank()) {
            return chain.filter(sanitizedExchange);
        }

        return webClient.post()
                .uri("/internal/auth/exchange")
                .header(INTERNAL_TOKEN_HEADER, internalSecret)
                .header(HttpHeaders.COOKIE, SESSION_COOKIE + "=" + sessionCookie.getValue())
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("audience", targetService))
                .exchangeToMono(resp -> {
                    if (resp.statusCode().is2xxSuccessful()) {
                        return resp.bodyToMono(String.class).flatMap(body -> {
                            String jwt = extractToken(body);
                            if (jwt == null || jwt.isBlank()) {
                                return chain.filter(sanitizedExchange);
                            }
                            ServerHttpRequest authed = sanitizedRequest.mutate()
                                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt)
                                    .build();
                            return chain.filter(sanitizedExchange.mutate().request(authed).build());
                        });
                    }
                    if (resp.statusCode().value() == HttpStatus.FORBIDDEN.value()) {
                        return resp.bodyToMono(String.class).defaultIfEmpty("{\"code\":1,\"message\":\"该账号已被冻结，无法继续操作\",\"data\":null}")
                                .flatMap(errBody -> {
                                    var out = sanitizedExchange.getResponse();
                                    out.setStatusCode(HttpStatus.FORBIDDEN);
                                    out.getHeaders().setContentType(MediaType.APPLICATION_JSON);
                                    DataBuffer buf = out.bufferFactory().wrap(errBody.getBytes(StandardCharsets.UTF_8));
                                    return out.writeWith(Mono.just(buf));
                                });
                    }
                    // Expired or unknown session -> forward anonymously (public endpoints still work, protected return 401).
                    return resp.releaseBody().then(chain.filter(sanitizedExchange));
                })
                .onErrorResume(err -> {
                    LOGGER.warn("Token exchange with hub-user failed for target {}: {}", targetService, err.getMessage());
                    return chain.filter(sanitizedExchange);
                });
    }

    private String extractToken(String body) {
        try {
            JsonNode node = objectMapper.readTree(body);
            return node.path("data").path("token").asString(null);
        } catch (Exception e) {
            return null;
        }
    }
}
