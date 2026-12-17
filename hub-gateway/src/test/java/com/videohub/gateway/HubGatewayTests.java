package com.videohub.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.test.context.TestPropertySource;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = {
        "spring.config.additional-location=optional:file:${user.home}/.videohub/cloud/services/hub-gateway.properties",
        "spring.cloud.nacos.discovery.enabled=false",
        "spring.cloud.nacos.discovery.register-enabled=false",
        "videohub.gateway.rate-limit.captcha-per-minute=3"
})
class HubGatewayTests {

    @LocalServerPort
    private int port;

    @Autowired
    private RouteLocator routeLocator;

    @Autowired
    private ReactiveStringRedisTemplate redisTemplate;

    private final HttpClient http = HttpClient.newBuilder().build();

    @Test
    void routesPriorityRateLimit429InternalBlockAndHealthWork() throws Exception {
        // 1. Actuator health is UP
        HttpResponse<String> health = http.send(
                HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/actuator/health")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(health.statusCode()).isEqualTo(200);
        assertThat(health.body()).contains("\"status\":\"UP\"");

        // 2. Verify all 9 routes exist in exact priority order (priority 1 & 2 first!)
        List<Route> routes = routeLocator.getRoutes().collectList().block();
        assertThat(routes).isNotNull();
        assertThat(routes).hasSizeGreaterThanOrEqualTo(9);
        assertThat(routes.get(0).getId()).isEqualTo("community-analytics-interaction");
        assertThat(routes.get(1).getId()).isEqualTo("analytics-legacy-views");

        // 3. Internal paths are never exposed externally
        HttpResponse<String> internalAttempt = http.send(
                HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/internal/auth/exchange")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(internalAttempt.statusCode()).isEqualTo(404);

        // 4. Acceptance criterion: high-frequency captcha requests exceeding limit return 429
        String rlIp = "198.51.100.77";
        String rlKey = "videohub:gw:rl:captcha:" + rlIp;
        redisTemplate.delete(rlKey).block();
        try {
            int got429 = 0;
            for (int i = 0; i < 5; i++) {
                HttpResponse<String> r = http.send(
                        HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/user/captcha"))
                                .header("X-Forwarded-For", rlIp)
                                .GET().build(),
                        HttpResponse.BodyHandlers.ofString());
                if (r.statusCode() == 429) {
                    got429++;
                }
            }
            assertThat(got429).isGreaterThanOrEqualTo(2);
        } finally {
            redisTemplate.delete(rlKey).block();
        }
    }
}
