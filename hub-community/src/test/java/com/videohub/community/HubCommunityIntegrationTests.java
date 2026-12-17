package com.videohub.community;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.videohub.community.client.VideoAccessClient;
import com.videohub.community.client.VideoAccessClient.VideoAccessInfo;
import com.videohub.community.config.SecurityConfig;
import com.videohub.community.service.CommunityEventConsumer;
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
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = {
        "spring.config.additional-location=optional:file:${user.home}/.videohub/cloud/services/hub-community.properties",
        "spring.cloud.nacos.discovery.enabled=false",
        "spring.cloud.nacos.discovery.register-enabled=false",
        "videohub.kafka.listeners.enabled=false"
})
class HubCommunityIntegrationTests {

    @TestConfiguration
    static class TestJwtConfig {
        private static final RSAKey TEST_RSA_KEY = createKey();

        private static RSAKey createKey() {
            try {
                KeyPairGenerator gen = KeyPairGenerator.getInstance("RSA");
                gen.initialize(2048);
                KeyPair kp = gen.generateKeyPair();
                return new RSAKey.Builder((RSAPublicKey) kp.getPublic())
                        .privateKey((RSAPrivateKey) kp.getPrivate())
                        .keyID("test-community-key")
                        .build();
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        }

        @Bean
        @Primary
        JwtDecoder testJwtDecoder() throws Exception {
            NimbusJwtDecoder decoder = NimbusJwtDecoder.withPublicKey(TEST_RSA_KEY.toRSAPublicKey()).build();
            decoder.setJwtValidator(SecurityConfig.createAudienceValidator("hub-community"));
            return decoder;
        }

        @Bean
        JwtEncoder testJwtEncoder() {
            return new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(TEST_RSA_KEY)));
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
    private CommunityEventConsumer eventConsumer;

    @MockitoBean
    private VideoAccessClient videoAccessClient;

    private final HttpClient http = HttpClient.newBuilder().build();

    private String url(String path) {
        return "http://127.0.0.1:" + port + path;
    }

    private String mintToken(int userId, String username, int roleId, List<String> roles, List<Integer> perms) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("hub-user")
                .subject(String.valueOf(userId))
                .audience(List.of("hub-community"))
                .issuedAt(now)
                .expiresAt(now.plusSeconds(120))
                .id(UUID.randomUUID().toString())
                .claim("uid", userId)
                .claim("username", username)
                .claim("roleId", roleId)
                .claim("roles", roles)
                .claim("permissions", perms)
                .build();
        JwsHeader header = JwsHeader.with(SignatureAlgorithm.RS256).keyId("test-community-key").build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    private HttpResponse<String> send(String method, String path, String bearerToken, String body) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(url(path)));
        if (bearerToken != null) {
            b.header("Authorization", "Bearer " + bearerToken);
        }
        if (body != null) {
            b.header("Content-Type", "application/json");
        }
        b.method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8));
        return http.send(b.build(), HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void manualModerationDoubleApproveConcurrencyDanmakuColorAndPinDeleteWork() throws Exception {
        int testVideoId = 800_000 + (int) (System.currentTimeMillis() % 80_000);
        when(videoAccessClient.checkAccess(eq(testVideoId), any(), any())).thenAnswer(inv -> {
            Integer uid = inv.getArgument(1);
            Integer roleId = inv.getArgument(2);
            boolean canManage = Integer.valueOf(4).equals(uid) || Integer.valueOf(4).equals(roleId);
            return new VideoAccessInfo(true, false, testVideoId, 4, 0, true, canManage, true);
        });

        String user2Token = mintToken(2, "12345670000", 1, List.of("ROLE_USER"), List.of(3));
        String user3Token = mintToken(3, "13615058728", 1, List.of("ROLE_USER"), List.of());
        String creator4Token = mintToken(4, "12345671111", 1, List.of("ROLE_USER"), List.of());
        String admin5Token = mintToken(5, "12345673333", 4, List.of("ROLE_ADMIN", "ROLE_USER"), List.of());

        try {
            // 1. User 2 submits comment -> enters pending (status=1), NOT visible to User 3
            HttpResponse<String> uploadRes = send("POST", "/comment/upload", user2Token,
                    "{\"videoId\":" + testVideoId + ",\"content\":\"待审测试评论\"}");
            assertThat(uploadRes.statusCode()).isEqualTo(200);
            assertThat(objectMapper.readTree(uploadRes.body()).path("data").asString()).isEqualTo("等待审核");

            JsonNode publicBefore = objectMapper.readTree(send("GET", "/comment/get?videoId=" + testVideoId, user3Token, null).body());
            assertThat(publicBefore.path("data").size()).isEqualTo(0);

            // Normal user cannot view pending queue
            assertThat(send("GET", "/comment/getCheckingComments", user2Token, null).statusCode()).isEqualTo(403);

            Integer commentId = jdbcTemplate.queryForObject(
                    "SELECT comment_id FROM comment WHERE video_id = ? ORDER BY comment_id DESC LIMIT 1",
                    Integer.class, testVideoId);

            // 2. Acceptance criterion: double-click approve emits ONLY ONE CommentApproved.v1 outbox event
            assertThat(send("PUT", "/comment/review?commentId=" + commentId, admin5Token, null).statusCode()).isEqualTo(200);
            assertThat(send("PUT", "/comment/review?commentId=" + commentId, admin5Token, null).statusCode()).isEqualTo(200);

            Integer approvedEvents = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM community_outbox_event WHERE event_type = 'CommentApproved.v1' AND dedup_key = ?",
                    Integer.class, "comment-approved:" + commentId);
            assertThat(approvedEvents).isEqualTo(1);

            // Now visible to User 3
            JsonNode publicAfter = objectMapper.readTree(send("GET", "/comment/get?videoId=" + testVideoId, user3Token, null).body());
            assertThat(publicAfter.path("data").size()).isEqualTo(1);

            // 3. Pin & delete ownership checks
            assertThat(send("PUT", "/comment/" + commentId + "/pin?pinned=true", user3Token, null).statusCode()).isEqualTo(403);
            assertThat(send("PUT", "/comment/" + commentId + "/pin?pinned=true", creator4Token, null).statusCode()).isEqualTo(200);
            assertThat(send("DELETE", "/comment/" + commentId, user3Token, null).statusCode()).isEqualTo(403);
            assertThat(send("DELETE", "/comment/" + commentId, user2Token, null).statusCode()).isEqualTo(200);

            // 4. Acceptance criterion: concurrent approve vs reject -> only ONE wins
            send("POST", "/comment/upload", user2Token, "{\"videoId\":" + testVideoId + ",\"content\":\"并发审核测试\"}");
            Integer raceCommentId = jdbcTemplate.queryForObject(
                    "SELECT comment_id FROM comment WHERE video_id = ? ORDER BY comment_id DESC LIMIT 1",
                    Integer.class, testVideoId);

            ExecutorService pool = Executors.newFixedThreadPool(2);
            CountDownLatch start = new CountDownLatch(1);
            Future<HttpResponse<String>> f1 = pool.submit(() -> {
                start.await();
                return send("PUT", "/comment/review?commentId=" + raceCommentId, admin5Token, null);
            });
            Future<HttpResponse<String>> f2 = pool.submit(() -> {
                start.await();
                return send("PUT", "/comment/reject?commentId=" + raceCommentId, admin5Token, null);
            });
            start.countDown();
            assertThat(f1.get().statusCode()).isEqualTo(200);
            assertThat(f2.get().statusCode()).isEqualTo(200);
            pool.shutdown();

            Integer finalStatus = jdbcTemplate.queryForObject(
                    "SELECT status FROM comment WHERE comment_id = ?", Integer.class, raceCommentId);
            assertThat(finalStatus).isIn(0, 2);
            Integer raceEvents = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM community_outbox_event WHERE event_type = 'CommentApproved.v1' AND dedup_key = ?",
                    Integer.class, "comment-approved:" + raceCommentId);
            assertThat(raceEvents).isEqualTo(finalStatus == 0 ? 1 : 0);

            // 5. Danmaku color permission enforcement + manual review
            send("POST", "/scrolling/upload", user3Token,
                    "{\"videoId\":" + testVideoId + ",\"content\":\"无彩色权限弹幕\",\"color\":\"#FF0000\",\"videoTime\":12.5}");
            send("POST", "/scrolling/upload", user2Token,
                    "{\"videoId\":" + testVideoId + ",\"content\":\"有彩色权限弹幕\",\"color\":\"#FF0000\",\"videoTime\":15.0}");

            // Pending danmaku must NOT appear in public /scrolling/get
            assertThat(objectMapper.readTree(send("GET", "/scrolling/get?videoId=" + testVideoId, null, null).body())
                    .path("data").size()).isEqualTo(0);

            String colorNoPerm = jdbcTemplate.queryForObject(
                    "SELECT color FROM scrolling WHERE video_id = ? AND content = '无彩色权限弹幕'", String.class, testVideoId);
            String colorWithPerm = jdbcTemplate.queryForObject(
                    "SELECT color FROM scrolling WHERE video_id = ? AND content = '有彩色权限弹幕'", String.class, testVideoId);
            assertThat(colorNoPerm).isEqualTo("#FFFFFF");
            assertThat(colorWithPerm).isEqualTo("#FF0000");

            // 6. VideoDeleted.v1 consumer cleans up comments, scrollings, and interactions
            eventConsumer.handleVideoDeleted("{\"eventId\":\"" + UUID.randomUUID() + "\",\"videoId\":" + testVideoId + "}");
            assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM comment WHERE video_id = ?", Integer.class, testVideoId)).isEqualTo(0);
            assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM scrolling WHERE video_id = ?", Integer.class, testVideoId)).isEqualTo(0);
        } finally {
            jdbcTemplate.update("DELETE FROM community_outbox_event WHERE aggregate_id = ?", String.valueOf(testVideoId));
            jdbcTemplate.update("DELETE FROM comment WHERE video_id = ?", testVideoId);
            jdbcTemplate.update("DELETE FROM scrolling WHERE video_id = ?", testVideoId);
        }
    }

    @Test
    void idempotentLikesFavoritesConcurrentMessageQuotaAndCooperationDedupWork() throws Exception {
        int testVideoId = 890_000 + (int) (System.currentTimeMillis() % 9_000);
        String user2Token = mintToken(2, "12345670000", 1, List.of("ROLE_USER"), List.of());
        String creator4Token = mintToken(4, "12345671111", 1, List.of("ROLE_USER"), List.of());

        try {
            // 1. Acceptance criterion: repeated PUT /videos/{id}/likes creates only 1 row & 1 event
            HttpResponse<String> l1 = send("PUT", "/videos/" + testVideoId + "/likes", user2Token, null);
            HttpResponse<String> l2 = send("PUT", "/videos/" + testVideoId + "/likes", user2Token, null);
            assertThat(l1.statusCode()).isEqualTo(200);
            assertThat(l2.statusCode()).isEqualTo(200);
            assertThat(objectMapper.readTree(l2.body()).path("data").path("likeCount").asInt()).isEqualTo(1);
            Integer likeEvents = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM community_outbox_event WHERE aggregate_id = ? AND event_type = 'VideoInteractionChanged.v1'",
                    Integer.class, String.valueOf(testVideoId));
            assertThat(likeEvents).isEqualTo(1);

            // Repeated PUT /videos/{id}/favorites creates only 1 row & 1 FavoriteChanged.v1 event
            assertThat(send("PUT", "/videos/" + testVideoId + "/favorites", user2Token, null).statusCode()).isEqualTo(200);
            assertThat(send("PUT", "/videos/" + testVideoId + "/favorites", user2Token, null).statusCode()).isEqualTo(200);
            Integer favEvents = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM community_outbox_event WHERE aggregate_id = ? AND event_type = 'FavoriteChanged.v1'",
                    Integer.class, testVideoId + ":2");
            assertThat(favEvents).isEqualTo(1);

            // DELETE likes & favorites cleanly removes
            assertThat(objectMapper.readTree(send("DELETE", "/videos/" + testVideoId + "/likes", user2Token, null).body())
                    .path("data").path("likeCount").asInt()).isEqualTo(0);
            assertThat(objectMapper.readTree(send("DELETE", "/videos/" + testVideoId + "/favorites", user2Token, null).body())
                    .path("data").path("favoriteCount").asInt()).isEqualTo(0);

            // 2. Acceptance criterion: non-mutual & unreplied concurrent 4 sends -> at most 3 succeed!
            jdbcTemplate.update("DELETE FROM message WHERE (sender_id = 4 AND receiver_id = 6) OR (sender_id = 6 AND receiver_id = 4)");
            ExecutorService pool = Executors.newFixedThreadPool(4);
            CountDownLatch gate = new CountDownLatch(1);
            List<Future<Integer>> futures = new ArrayList<>();
            for (int i = 0; i < 4; i++) {
                final int idx = i;
                futures.add(pool.submit(() -> {
                    gate.await();
                    HttpResponse<String> r = send("POST", "/message/sendMessage", creator4Token,
                            "{\"receiverId\":6,\"content\":\"并发私信测试 #" + idx + "\"}");
                    return objectMapper.readTree(r.body()).path("code").asInt();
                }));
            }
            gate.countDown();
            int successes = 0;
            for (Future<Integer> f : futures) {
                if (f.get() == 0) {
                    successes++;
                }
            }
            pool.shutdown();
            assertThat(successes).isEqualTo(3);

            Integer storedMessages = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM message WHERE sender_id = 4 AND receiver_id = 6", Integer.class);
            assertThat(storedMessages).isEqualTo(3);

            // IDOR protection on /message/contacts & /message/conversation
            assertThat(send("GET", "/message/contacts?userId=4", user2Token, null).statusCode()).isEqualTo(403);
            assertThat(send("GET", "/message/conversation?userId=4&targetId=6", user2Token, null).statusCode()).isEqualTo(403);

            // 3. CooperationChanged.v1 deduplication by (requestId, version, receiverId)
            int coopReqId = 77700 + (int) (System.currentTimeMillis() % 100);
            String coopPayload = "{\"requestId\":" + coopReqId + ",\"version\":1,\"senderId\":6,\"receiverId\":4,\"messageContent\":\"【商业合作邀约】测试去重\"}";
            eventConsumer.handleCooperationChanged(coopPayload);
            eventConsumer.handleCooperationChanged(coopPayload);
            Integer coopMsgs = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM message WHERE sender_id = 6 AND receiver_id = 4 AND content = '【商业合作邀约】测试去重'",
                    Integer.class);
            assertThat(coopMsgs).isEqualTo(1);
        } finally {
            jdbcTemplate.update("DELETE FROM video_interaction WHERE video_id = ?", testVideoId);
            jdbcTemplate.update("DELETE FROM community_outbox_event WHERE aggregate_id IN (?, ?)",
                    String.valueOf(testVideoId), testVideoId + ":2");
            jdbcTemplate.update("DELETE FROM message WHERE (sender_id = 4 AND receiver_id = 6) OR (sender_id = 6 AND receiver_id = 4)");
            jdbcTemplate.update("DELETE FROM cooperation_message_dedup WHERE receiver_id = 4 AND event_version = 1");
        }
    }
}
