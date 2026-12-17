package com.videohub.business;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.videohub.business.config.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.TestPropertySource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = {
        "spring.config.additional-location=optional:file:${user.home}/.videohub/cloud/services/hub-business.properties",
        "spring.cloud.nacos.discovery.enabled=false",
        "spring.cloud.nacos.discovery.register-enabled=false"
})
class HubBusinessIntegrationTests {

    @TestConfiguration
    static class TestJwtConfig {
        private static final RSAKey KEY = createKey();

        private static RSAKey createKey() {
            try {
                KeyPairGenerator g = KeyPairGenerator.getInstance("RSA");
                g.initialize(2048);
                KeyPair kp = g.generateKeyPair();
                return new RSAKey.Builder((RSAPublicKey) kp.getPublic())
                        .privateKey((RSAPrivateKey) kp.getPrivate())
                        .keyID("test-business-key")
                        .build();
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        }

        @Bean
        @Primary
        JwtDecoder testJwtDecoder() throws Exception {
            NimbusJwtDecoder decoder = NimbusJwtDecoder.withPublicKey(KEY.toRSAPublicKey()).build();
            decoder.setJwtValidator(SecurityConfig.createAudienceValidator("hub-business"));
            return decoder;
        }

        @Bean
        JwtEncoder testJwtEncoder() {
            return new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(KEY)));
        }
    }

    @LocalServerPort
    private int port;

    @Autowired
    private JwtEncoder jwtEncoder;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private final HttpClient http = HttpClient.newBuilder().build();

    private String mintToken(int userId, String username, int roleId, List<String> roles) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("hub-user")
                .subject(String.valueOf(userId))
                .audience(List.of("hub-business"))
                .issuedAt(now)
                .expiresAt(now.plusSeconds(120))
                .id(UUID.randomUUID().toString())
                .claim("uid", userId)
                .claim("username", username)
                .claim("roleId", roleId)
                .claim("roles", roles)
                .build();
        return jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(SignatureAlgorithm.RS256).keyId("test-business-key").build(), claims)).getTokenValue();
    }

    private HttpResponse<String> send(String method, String path, String token, String body) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path));
        if (token != null) b.header("Authorization", "Bearer " + token);
        if (body != null) b.header("Content-Type", "application/json");
        b.method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8));
        return http.send(b.build(), HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void concurrentOrderSpendIdempotentRejectRefundImpressionUvAndCooperationOutboxWork() throws Exception {
        String advertiser6Token = mintToken(6, "12345672222", 3, List.of("ROLE_ADVERTISER", "ROLE_USER"));
        String admin5Token = mintToken(5, "12345673333", 4, List.of("ROLE_ADMIN", "ROLE_ADVERTISER", "ROLE_USER"));
        String creator4Token = mintToken(4, "12345671111", 1, List.of("ROLE_USER"));
        String user2Token = mintToken(2, "12345670000", 1, List.of("ROLE_USER"));

        Integer orderId = null;
        Integer firstAdId = null;
        Integer secondAdId = null;
        Integer coopId = null;

        try {
            // 1. Server enforces official price 6800.00 for 7d plan regardless of client total=1
            HttpResponse<String> orderRes = send("POST", "/adSlotOrder/createOrder", advertiser6Token,
                    "{\"leaseTerm\":7,\"total\":1}");
            assertThat(orderRes.statusCode()).isEqualTo(200);
            JsonNode orderData = objectMapper.readTree(orderRes.body()).path("data");
            orderId = orderData.path("adSlotOrderId").asInt();
            assertThat(orderData.path("total").asDouble()).isEqualTo(6800.00);
            assertThat(orderData.path("paymentStatus").asString()).isEqualTo("UNPAID");

            // Normal user cannot create orders or review ads
            assertThat(send("POST", "/adSlotOrder/createOrder", user2Token, "{\"leaseTerm\":7}").statusCode()).isEqualTo(403);
            assertThat(send("GET", "/advertisement/pending", advertiser6Token, null).statusCode()).isEqualTo(403);

            // Confirm payment -> PAID
            assertThat(send("POST", "/adSlotOrder/confirmPayment?orderId=" + orderId, advertiser6Token, null).statusCode()).isEqualTo(200);

            // 2. Acceptance criterion: 2 concurrent placements on the SAME paid order -> ONLY 1 ad created!
            final int targetOrderId = orderId;
            ExecutorService pool = Executors.newFixedThreadPool(2);
            CountDownLatch gate = new CountDownLatch(1);
            String adBody = "{\"title\":\"并发测试广告\",\"filePath\":\"https://example.com\",\"coverImg\":\"/media/ad.png\",\"adSlotOrderId\":" + targetOrderId + "}";
            Future<JsonNode> f1 = pool.submit(() -> {
                gate.await();
                return objectMapper.readTree(send("POST", "/advertisement/uploadAdvertisement", advertiser6Token, adBody).body());
            });
            Future<JsonNode> f2 = pool.submit(() -> {
                gate.await();
                return objectMapper.readTree(send("POST", "/advertisement/uploadAdvertisement", advertiser6Token, adBody).body());
            });
            gate.countDown();
            JsonNode r1 = f1.get();
            JsonNode r2 = f2.get();
            pool.shutdown();

            int createdCount = (r1.path("code").asInt() == 0 ? 1 : 0) + (r2.path("code").asInt() == 0 ? 1 : 0);
            assertThat(createdCount).isEqualTo(1);
            firstAdId = r1.path("code").asInt() == 0
                    ? r1.path("data").path("advertisementId").asInt()
                    : r2.path("data").path("advertisementId").asInt();

            // 3. Acceptance criterion: double reject refunds quota ONLY ONCE
            assertThat(send("POST", "/advertisement/review?advertisementId=" + firstAdId + "&approved=false", admin5Token, null).statusCode()).isEqualTo(200);
            assertThat(send("POST", "/advertisement/review?advertisementId=" + firstAdId + "&approved=false", admin5Token, null).statusCode()).isEqualTo(200);
            Integer orderStatusAfterRefund = jdbcTemplate.queryForObject(
                    "SELECT status FROM ad_slot_order WHERE ad_slot_order_id = ?", Integer.class, orderId);
            assertThat(orderStatusAfterRefund).isEqualTo(0);

            // Reuse refunded order -> submit & approve -> ACTIVE
            JsonNode secondAdRes = objectMapper.readTree(
                    send("POST", "/advertisement/uploadAdvertisement", advertiser6Token, adBody).body());
            assertThat(secondAdRes.path("code").asInt()).isEqualTo(0);
            secondAdId = secondAdRes.path("data").path("advertisementId").asInt();

            assertThat(send("POST", "/advertisement/review?advertisementId=" + secondAdId + "&approved=true", admin5Token, null).statusCode()).isEqualTo(200);

            // Zero-impression analytics displays "暂无数据"
            JsonNode zeroAnalytics = objectMapper.readTree(
                    send("GET", "/advertisement/analytics?advertisementId=" + secondAdId + "&range=7d", advertiser6Token, null).body()).path("data").path("summary");
            assertThat(zeroAnalytics.path("ctrDisplay").asString()).isEqualTo("暂无数据");

            // 4. Acceptance criterion: same visitor 2 impressions on same day -> 2 impressions, 1 UV; +1 click -> CTR=50%
            assertThat(send("POST", "/advertisement/impression", null,
                    "{\"advertisementId\":" + secondAdId + ",\"visitorKey\":\"same-v1\"}").statusCode()).isEqualTo(200);
            assertThat(send("POST", "/advertisement/impression", null,
                    "{\"advertisementId\":" + secondAdId + ",\"visitorKey\":\"same-v1\"}").statusCode()).isEqualTo(200);
            assertThat(send("POST", "/advertisement/click", null,
                    "{\"advertisementId\":" + secondAdId + ",\"visitorKey\":\"same-v1\"}").statusCode()).isEqualTo(200);

            JsonNode stats = objectMapper.readTree(
                    send("GET", "/advertisement/analytics?advertisementId=" + secondAdId + "&range=7d", advertiser6Token, null).body()).path("data").path("summary");
            assertThat(stats.path("impressions").asInt()).isEqualTo(2);
            assertThat(stats.path("uniqueVisitors").asInt()).isEqualTo(1);
            assertThat(stats.path("clicks").asInt()).isEqualTo(1);
            assertThat(stats.path("ctr").asDouble()).isEqualTo(50.0);

            // 5. Cooperation request + conditional update + Outbox CooperationChanged.v1
            HttpResponse<String> coopRes = send("POST", "/cooperation/create", advertiser6Token,
                    "{\"targetUserId\":4,\"cooperationType\":\"定制商单视频\",\"contactMethod\":\"EMAIL\",\"contactInfo\":\"bd@test.com\",\"budget\":8800,\"subject\":\"微服务合作测试\",\"detail\":\"合作详情\"}");
            assertThat(coopRes.statusCode()).isEqualTo(200);
            coopId = objectMapper.readTree(coopRes.body()).path("data").path("requestId").asInt();

            // Unrelated user 2 cannot accept
            assertThat(send("PUT", "/cooperation/" + coopId + "/status", user2Token,
                    "{\"status\":\"ACCEPTED\",\"replyNote\":\"冒充\"}").statusCode()).isEqualTo(403);

            // Creator 4 accepts -> version=2 & emits second CooperationChanged.v1 outbox event
            HttpResponse<String> acceptRes = send("PUT", "/cooperation/" + coopId + "/status", creator4Token,
                    "{\"status\":\"ACCEPTED\",\"replyNote\":\"同意合作\"}");
            assertThat(acceptRes.statusCode()).isEqualTo(200);
            assertThat(objectMapper.readTree(acceptRes.body()).path("data").path("status").asString()).isEqualTo("ACCEPTED");
            assertThat(objectMapper.readTree(acceptRes.body()).path("data").path("version").asInt()).isEqualTo(2);

            // Second status update fails cleanly (no longer PENDING)
            JsonNode secondUpdate = objectMapper.readTree(
                    send("PUT", "/cooperation/" + coopId + "/status", advertiser6Token, "{\"status\":\"CANCELLED\"}").body());
            assertThat(secondUpdate.path("code").asInt()).isEqualTo(1);

            Integer coopOutboxCount = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM business_outbox_event WHERE aggregate_id = ? AND event_type = 'CooperationChanged.v1'",
                    Integer.class, String.valueOf(coopId));
            assertThat(coopOutboxCount).isEqualTo(2);
        } finally {
            if (secondAdId != null) jdbcTemplate.update("DELETE FROM advertisement WHERE advertisement_id = ?", secondAdId);
            if (firstAdId != null) jdbcTemplate.update("DELETE FROM advertisement WHERE advertisement_id = ?", firstAdId);
            if (orderId != null) jdbcTemplate.update("DELETE FROM ad_slot_order WHERE ad_slot_order_id = ?", orderId);
            if (coopId != null) {
                jdbcTemplate.update("DELETE FROM business_outbox_event WHERE aggregate_id = ?", String.valueOf(coopId));
                jdbcTemplate.update("DELETE FROM cooperation_request WHERE request_id = ?", coopId);
            }
        }
    }
}
