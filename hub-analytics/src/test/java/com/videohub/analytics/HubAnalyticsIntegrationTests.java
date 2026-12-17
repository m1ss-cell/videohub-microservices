package com.videohub.analytics;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.videohub.analytics.client.VideoOwnershipClient;
import com.videohub.analytics.client.VideoOwnershipClient.VideoAccess;
import com.videohub.analytics.config.SecurityConfig;
import com.videohub.analytics.service.AnalyticsEventConsumer;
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
import org.springframework.test.context.bean.override.mockito.MockitoBean;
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
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = {
        "spring.config.additional-location=optional:file:${user.home}/.videohub/cloud/services/hub-analytics.properties",
        "spring.cloud.nacos.discovery.enabled=false",
        "spring.cloud.nacos.discovery.register-enabled=false",
        "videohub.kafka.listeners.enabled=false"
})
class HubAnalyticsIntegrationTests {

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
                        .keyID("test-analytics-key")
                        .build();
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        }

        @Bean
        @Primary
        JwtDecoder testJwtDecoder() throws Exception {
            NimbusJwtDecoder decoder = NimbusJwtDecoder.withPublicKey(KEY.toRSAPublicKey()).build();
            decoder.setJwtValidator(SecurityConfig.createAudienceValidator("hub-analytics"));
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

    @Autowired
    private AnalyticsEventConsumer consumer;

    @MockitoBean
    private VideoOwnershipClient ownershipClient;

    private final HttpClient http = HttpClient.newBuilder().build();

    private String mintToken(int userId, String username, int roleId, List<String> roles) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("hub-user")
                .subject(String.valueOf(userId))
                .audience(List.of("hub-analytics"))
                .issuedAt(now)
                .expiresAt(now.plusSeconds(120))
                .id(UUID.randomUUID().toString())
                .claim("uid", userId)
                .claim("username", username)
                .claim("roleId", roleId)
                .claim("roles", roles)
                .build();
        return jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(SignatureAlgorithm.RS256).keyId("test-analytics-key").build(), claims)).getTokenValue();
    }

    private HttpResponse<String> send(String method, String path, String token, String body) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path));
        if (token != null) b.header("Authorization", "Bearer " + token);
        if (body != null) b.header("Content-Type", "application/json");
        b.method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8));
        return http.send(b.build(), HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void idempotentReplayCrossDayLikeCancelSessionDedupAndOwnershipWork() throws Exception {
        int videoId = 700_000 + (int) (System.currentTimeMillis() % 70_000);
        when(ownershipClient.verifyAccess(eq(videoId), any(), any())).thenAnswer(inv -> {
            Integer uid = inv.getArgument(1);
            Integer roleId = inv.getArgument(2);
            boolean canManage = Integer.valueOf(4).equals(uid) || Integer.valueOf(4).equals(roleId);
            return new VideoAccess(true, false, 4, canManage, true);
        });

        String creator4Token = mintToken(4, "12345671111", 1, List.of("ROLE_USER"));
        String user2Token = mintToken(2, "12345670000", 1, List.of("ROLE_USER"));

        try {
            // 1. Play session dedup: same playSessionId twice -> only 1 view counted; different session same visitor -> 2 views, 1 UV
            String sess1 = "sess-" + UUID.randomUUID();
            String sess2 = "sess-" + UUID.randomUUID();
            assertThat(send("POST", "/analytics/video/view", null,
                    "{\"videoId\":" + videoId + ",\"source\":\"搜索\",\"visitorKey\":\"v1\",\"playSessionId\":\"" + sess1 + "\"}").statusCode()).isEqualTo(200);
            assertThat(send("POST", "/analytics/video/view", null,
                    "{\"videoId\":" + videoId + ",\"source\":\"搜索\",\"visitorKey\":\"v1\",\"playSessionId\":\"" + sess1 + "\"}").statusCode()).isEqualTo(200);
            assertThat(send("POST", "/analytics/video/view", null,
                    "{\"videoId\":" + videoId + ",\"source\":\"搜索\",\"visitorKey\":\"v1\",\"playSessionId\":\"" + sess2 + "\"}").statusCode()).isEqualTo(200);

            // 2. Completion settled at most ONCE per playSessionId (progress 96% + page leave)
            assertThat(send("POST", "/analytics/video/watch-progress", null,
                    "{\"videoId\":" + videoId + ",\"watchSeconds\":60,\"progressPct\":96.0,\"completed\":true,\"playSessionId\":\"" + sess1 + "\"}").statusCode()).isEqualTo(200);
            assertThat(send("POST", "/analytics/video/watch-progress", null,
                    "{\"videoId\":" + videoId + ",\"watchSeconds\":5,\"progressPct\":100.0,\"completed\":true,\"playSessionId\":\"" + sess1 + "\"}").statusCode()).isEqualTo(200);

            // 3. Acceptance criterion: replay same batch of events twice -> totals unchanged!
            String commentEvtId = UUID.randomUUID().toString();
            String commentEvt = "{\"eventId\":\"" + commentEvtId + "\",\"videoId\":" + videoId + "}";
            assertThat(consumer.handleCommentApproved(commentEvt)).isTrue();
            assertThat(consumer.handleCommentApproved(commentEvt)).isFalse();

            // 4. Acceptance criterion: liked yesterday (+1), unliked today (-1) -> currentLikes == 0!
            String yesterday = LocalDate.now().minusDays(1).toString();
            String today = LocalDate.now().toString();
            String likeEvt = "{\"eventId\":\"" + UUID.randomUUID() + "\",\"videoId\":" + videoId + ",\"type\":\"LIKE\",\"delta\":1,\"statDate\":\"" + yesterday + "\"}";
            String unlikeEvt = "{\"eventId\":\"" + UUID.randomUUID() + "\",\"videoId\":" + videoId + ",\"type\":\"LIKE\",\"delta\":-1,\"statDate\":\"" + today + "\"}";
            consumer.handleInteractionChanged(likeEvt);
            consumer.handleInteractionChanged(likeEvt); // replay is idempotent
            consumer.handleInteractionChanged(unlikeEvt);

            // 5. Ownership & IDOR checks
            assertThat(send("GET", "/analytics/video/detail?videoId=" + videoId, user2Token, null).statusCode()).isEqualTo(403);
            assertThat(send("GET", "/video/getCountByVideoId?videoId=" + videoId, user2Token, null).statusCode()).isEqualTo(403);
            assertThat(send("GET", "/analytics/creator/overview?userId=4", user2Token, null).statusCode()).isEqualTo(403);

            // Owner retrieves video detail & verifies all aggregated metrics
            HttpResponse<String> detailRes = send("GET", "/analytics/video/detail?videoId=" + videoId + "&range=7d", creator4Token, null);
            assertThat(detailRes.statusCode()).isEqualTo(200);
            JsonNode summary = objectMapper.readTree(detailRes.body()).path("data").path("summary");
            assertThat(summary.path("totalViews").asInt()).isEqualTo(2);
            assertThat(summary.path("uniqueViewers").asInt()).isEqualTo(1);
            assertThat(summary.path("completionCount").asInt()).isEqualTo(1);
            assertThat(summary.path("currentComments").asInt()).isEqualTo(1);
            assertThat(summary.path("currentLikes").asInt()).isEqualTo(0);

            // Last 6 months views endpoint works for owner
            HttpResponse<String> monthsRes = send("GET", "/video/getCountByVideoId?videoId=" + videoId, creator4Token, null);
            assertThat(monthsRes.statusCode()).isEqualTo(200);
            assertThat(objectMapper.readTree(monthsRes.body()).path("data").size()).isEqualTo(6);
            assertThat(objectMapper.readTree(monthsRes.body()).path("data").get(5).asInt()).isEqualTo(2);

            // Creator overview succeeds for owner
            HttpResponse<String> ovRes = send("GET", "/analytics/creator/overview?userId=4&range=7d", creator4Token, null);
            assertThat(ovRes.statusCode()).isEqualTo(200);
        } finally {
            jdbcTemplate.update("DELETE FROM play_session_dedup WHERE video_id = ?", videoId);
            jdbcTemplate.update("DELETE FROM video_retention_bucket WHERE video_id = ?", videoId);
            jdbcTemplate.update("DELETE FROM video_traffic_source WHERE video_id = ?", videoId);
            jdbcTemplate.update("DELETE FROM video_viewer_daily WHERE video_id = ?", videoId);
            jdbcTemplate.update("DELETE FROM video_daily_stats WHERE video_id = ?", videoId);
            jdbcTemplate.update("DELETE FROM video_current_stats WHERE video_id = ?", videoId);
            jdbcTemplate.update("DELETE FROM views WHERE video_id = ?", videoId);
            jdbcTemplate.update("DELETE FROM video_meta_projection WHERE video_id = ?", videoId);
        }
    }
}
