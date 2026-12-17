package com.videohub.video;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.videohub.video.config.SecurityConfig;
import com.videohub.video.security.InternalServiceTokenFilter;
import com.videohub.video.service.VideoEventConsumer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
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
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = {
        "spring.config.additional-location=optional:file:${user.home}/.videohub/cloud/services/hub-video.properties",
        "spring.cloud.nacos.discovery.enabled=false",
        "spring.cloud.nacos.discovery.register-enabled=false",
        "videohub.kafka.listeners.enabled=false",
        "videohub.oss.access-key-id=",
        "videohub.oss.access-key-secret="
})
class HubVideoIntegrationTests {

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
                        .keyID("test-hub-user-key")
                        .build();
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        }

        @Bean
        @Primary
        JwtDecoder testJwtDecoder() throws Exception {
            NimbusJwtDecoder decoder = NimbusJwtDecoder.withPublicKey(TEST_RSA_KEY.toRSAPublicKey()).build();
            decoder.setJwtValidator(SecurityConfig.createAudienceValidator("hub-video"));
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
    private VideoEventConsumer videoEventConsumer;

    @Value("${videohub.internal.shared-secret}")
    private String internalSecret;

    @Value("${videohub.media.local-hls-root:${java.io.tmpdir}/videohub-hls}")
    private String localHlsRoot;

    private final HttpClient http = HttpClient.newBuilder().build();

    private String url(String path) {
        return "http://127.0.0.1:" + port + path;
    }

    private String mintToken(int userId, String username, int roleId, List<String> roles, List<Integer> perms, String audience) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("hub-user")
                .subject(String.valueOf(userId))
                .audience(List.of(audience))
                .issuedAt(now)
                .expiresAt(now.plusSeconds(120))
                .id(UUID.randomUUID().toString())
                .claim("uid", userId)
                .claim("username", username)
                .claim("roleId", roleId)
                .claim("roles", roles)
                .claim("permissions", perms)
                .build();
        JwsHeader header = JwsHeader.with(SignatureAlgorithm.RS256).keyId("test-hub-user-key").build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    private HttpResponse<String> send(String method, String path, String bearerToken, String body, Map<String, String> headers) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(url(path)));
        if (bearerToken != null) {
            b.header("Authorization", "Bearer " + bearerToken);
        }
        if (body != null) {
            b.header("Content-Type", "application/json");
        }
        if (headers != null) {
            headers.forEach(b::header);
        }
        b.method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8));
        return http.send(b.build(), HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void feedSearchAudienceValidationAndPublicMediaRestrictionsWork() throws Exception {
        // 1. Public feed search works with local author projection
        String keyword = URLEncoder.encode("魔术", StandardCharsets.UTF_8);
        HttpResponse<String> feedRes = send("GET", "/video/feed?keyword=" + keyword + "&sort=latest&page=1&pageSize=12", null, null, null);
        assertThat(feedRes.statusCode()).isEqualTo(200);
        JsonNode feedJson = objectMapper.readTree(feedRes.body());
        assertThat(feedJson.path("code").asInt()).isEqualTo(0);
        assertThat(feedJson.path("data").path("total").asInt()).isGreaterThanOrEqualTo(2);
        assertThat(feedJson.path("data").path("items").get(0).path("uploaderNickname").asString()).isEqualTo("up");

        // 2. Following feed requires auth; wrong-audience token rejected with 401
        assertThat(send("GET", "/video/followingFeed", null, null, null).statusCode()).isEqualTo(401);
        String wrongAudToken = mintToken(2, "12345670000", 1, List.of("ROLE_USER"), List.of(1), "hub-community");
        assertThat(send("GET", "/video/followingFeed", wrongAudToken, null, null).statusCode()).isEqualTo(401);

        String user2Token = mintToken(2, "12345670000", 1, List.of("ROLE_USER"), List.of(1), "hub-video");
        HttpResponse<String> followFeed = send("GET", "/video/followingFeed", user2Token, null, null);
        assertThat(followFeed.statusCode()).isEqualTo(200);
        assertThat(objectMapper.readTree(followFeed.body()).path("data").path("total").asInt()).isGreaterThanOrEqualTo(16);

        // 3. Raw video file access via /media/{uuid}.mp4 is strictly forbidden (403)
        HttpResponse<String> rawVideoAttempt = send("GET", "/media/00000000-0000-0000-0000-000000000001.mp4", null, null, null);
        assertThat(rawVideoAttempt.statusCode()).isEqualTo(403);
    }

    @Test
    void directUploadOutboxPlaybackAuthOffShelfSourceReplaceAndSoftDeleteWork() throws Exception {
        String creator4Token = mintToken(4, "12345671111", 1, List.of("ROLE_USER"), List.of(), "hub-video");
        String hdUser2Token = mintToken(2, "12345670000", 1, List.of("ROLE_USER"), List.of(1), "hub-video");
        String user3Token = mintToken(3, "13615058728", 1, List.of("ROLE_USER"), List.of(), "hub-video");
        String admin5Token = mintToken(5, "12345673333", 4, List.of("ROLE_ADMIN", "ROLE_USER"), List.of(), "hub-video");

        Integer createdVideoId = null;
        String uploadId = null;
        Path videoHlsDir = null;

        try {
            // 1. Direct upload authorization & completion
            HttpResponse<String> initRes = send("POST", "/media/uploads", creator4Token,
                    "{\"purpose\":\"VIDEO_SOURCE\",\"filename\":\"demo.mp4\",\"contentType\":\"video/mp4\",\"size\":1048576}", null);
            assertThat(initRes.statusCode()).isEqualTo(200);
            JsonNode initJson = objectMapper.readTree(initRes.body()).path("data");
            uploadId = initJson.path("uploadId").asString();
            assertThat(initJson.path("objectKey").asString()).startsWith("raw-videos/");

            // Another user cannot complete creator 4's upload
            HttpResponse<String> hijackComplete = send("POST", "/media/uploads/" + uploadId + "/complete", user3Token,
                    "{\"actualSize\":1048576,\"checksum\":\"sha256:abc\"}", null);
            assertThat(hijackComplete.statusCode()).isEqualTo(403);

            HttpResponse<String> completeRes = send("POST", "/media/uploads/" + uploadId + "/complete", creator4Token,
                    "{\"actualSize\":1048576,\"checksum\":\"sha256:abc\"}", null);
            assertThat(completeRes.statusCode()).isEqualTo(200);
            String assetId = objectMapper.readTree(completeRes.body()).path("data").path("assetId").asString();
            assertThat(assetId).startsWith("asset_");

            // 2. Submit video referencing completed assetId -> writes video + TranscodeRequested.v1 outbox in same tx
            HttpResponse<String> createRes = send("POST", "/video/uploadVideo", creator4Token,
                    "{\"title\":\"微服务视频测试\",\"description\":\"测试直传与播放鉴权\",\"sourceAssetId\":\"" + assetId + "\",\"category\":\"数码科技\",\"tags\":\"微服务,HLS\"}", null);
            assertThat(createRes.statusCode()).isEqualTo(200);
            JsonNode createdVideo = objectMapper.readTree(createRes.body()).path("data");
            createdVideoId = createdVideo.path("videoId").asInt();
            assertThat(createdVideo.path("sourceVersion").asInt()).isEqualTo(1);
            assertThat(createdVideo.path("hlsStatus").asString()).isEqualTo("NONE");

            Integer outboxCountAfterCreate = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM video_outbox_event WHERE aggregate_id = ? AND event_type = 'TranscodeRequested.v1'",
                    Integer.class, String.valueOf(createdVideoId));
            assertThat(outboxCountAfterCreate).isEqualTo(1);

            // Reading details must NOT schedule transcode
            assertThat(send("GET", "/video/getVideoById?videoId=" + createdVideoId, null, null, null).statusCode()).isEqualTo(200);
            Integer outboxCountAfterGet = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM video_outbox_event WHERE aggregate_id = ? AND event_type = 'TranscodeRequested.v1'",
                    Integer.class, String.valueOf(createdVideoId));
            assertThat(outboxCountAfterGet).isEqualTo(1);

            // Before transcode finishes: playback returns playable=false and never falls back to raw filePath
            HttpResponse<String> prePlayback = send("GET", "/video/" + createdVideoId + "/playback", null, null, null);
            assertThat(prePlayback.statusCode()).isEqualTo(200);
            assertThat(objectMapper.readTree(prePlayback.body()).path("data").path("playable").asBoolean()).isFalse();

            // Non-owner cannot trigger /hls/prepare
            assertThat(send("POST", "/video/" + createdVideoId + "/hls/prepare", user3Token, null, null).statusCode()).isEqualTo(403);

            // 3. Simulate worker TranscodeStarted.v1 -> TranscodeCompleted.v1 (v1) + local HLS files
            videoEventConsumer.handleTranscodeStarted(
                    "{\"eventId\":\"" + UUID.randomUUID() + "\",\"videoId\":" + createdVideoId + ",\"sourceVersion\":1}");
            assertThat(objectMapper.readTree(send("GET", "/video/getVideoById?videoId=" + createdVideoId, null, null, null).body())
                    .path("data").path("hlsStatus").asString()).isEqualTo("PROCESSING");

            videoHlsDir = Path.of(localHlsRoot, String.valueOf(createdVideoId), "v1");
            Files.createDirectories(videoHlsDir.resolve("480p"));
            Files.createDirectories(videoHlsDir.resolve("1080p"));
            Files.writeString(videoHlsDir.resolve("480p/index.m3u8"), "#EXTM3U\nseg_000.ts\n");
            Files.writeString(videoHlsDir.resolve("480p/seg_000.ts"), "dummy-480p-ts");
            Files.writeString(videoHlsDir.resolve("1080p/index.m3u8"), "#EXTM3U\nseg_000.ts\n");
            Files.writeString(videoHlsDir.resolve("1080p/seg_000.ts"), "dummy-1080p-ts");

            videoEventConsumer.handleTranscodeCompleted(
                    "{\"eventId\":\"" + UUID.randomUUID() + "\",\"videoId\":" + createdVideoId + ",\"sourceVersion\":1}");

            // 4. Playback authorization & HLS 480p vs 1080p enforcement
            JsonNode guestPlay = objectMapper.readTree(send("GET", "/video/" + createdVideoId + "/playback", null, null, null).body()).path("data");
            assertThat(guestPlay.path("playable").asBoolean()).isTrue();
            assertThat(guestPlay.path("allowedQualities").size()).isEqualTo(1);
            assertThat(guestPlay.path("allowedQualities").get(0).asString()).isEqualTo("480p");

            assertThat(send("GET", "/media/hls/" + createdVideoId + "/master.m3u8", null, null, null).body())
                    .contains("480p/index.m3u8").doesNotContain("1080p/index.m3u8");
            assertThat(send("GET", "/media/hls/" + createdVideoId + "/480p/seg_000.ts", null, null, null).statusCode()).isEqualTo(200);
            assertThat(send("GET", "/media/hls/" + createdVideoId + "/1080p/index.m3u8", null, null, null).statusCode()).isEqualTo(403);
            assertThat(send("GET", "/media/hls/" + createdVideoId + "/1080p/seg_000.ts", creator4Token, null, null).statusCode()).isEqualTo(403);

            // HD user (permission=1) gets both 480p and 1080p
            JsonNode hdPlay = objectMapper.readTree(send("GET", "/video/" + createdVideoId + "/playback", hdUser2Token, null, null).body()).path("data");
            assertThat(hdPlay.path("allowedQualities").size()).isEqualTo(2);
            assertThat(send("GET", "/media/hls/" + createdVideoId + "/master.m3u8", hdUser2Token, null, null).body())
                    .contains("480p/index.m3u8").contains("1080p/index.m3u8");
            assertThat(send("GET", "/media/hls/" + createdVideoId + "/1080p/seg_000.ts", hdUser2Token, null, null).statusCode()).isEqualTo(200);

            // 5. Off-shelf hides from favorites & playback; re-publish does NOT re-transcode
            videoEventConsumer.handleFavoriteChanged(
                    "{\"eventId\":\"" + UUID.randomUUID() + "\",\"userId\":3,\"videoId\":" + createdVideoId + ",\"action\":\"ADD\",\"eventVersion\":1}");
            assertThat(objectMapper.readTree(send("GET", "/video/favorites", user3Token, null, null).body())
                    .path("data").path("total").asInt()).isGreaterThanOrEqualTo(1);

            assertThat(send("PATCH", "/video/" + createdVideoId + "/status?status=1", creator4Token, null, null).statusCode()).isEqualTo(200);
            assertThat(send("GET", "/video/" + createdVideoId + "/playback", user3Token, null, null).statusCode()).isEqualTo(403);
            assertThat(objectMapper.readTree(send("GET", "/video/favorites", user3Token, null, null).body())
                    .path("data").path("items").toString()).doesNotContain("\"videoId\":" + createdVideoId);
            // Owner still sees off-shelf video
            assertThat(objectMapper.readTree(send("GET", "/video/getVideoById?videoId=" + createdVideoId, creator4Token, null, null).body())
                    .path("code").asInt()).isEqualTo(0);

            // Re-publish -> no new TranscodeRequested.v1 outbox event
            assertThat(send("PATCH", "/video/" + createdVideoId + "/status?status=0", creator4Token, null, null).statusCode()).isEqualTo(200);
            Integer outboxCountAfterRepublish = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM video_outbox_event WHERE aggregate_id = ? AND event_type = 'TranscodeRequested.v1'",
                    Integer.class, String.valueOf(createdVideoId));
            assertThat(outboxCountAfterRepublish).isEqualTo(1);

            // 6. Source replacement increments sourceVersion to 2 while keeping v1 playable
            HttpResponse<String> replaceRes = send("PUT", "/video/update", creator4Token,
                    "{\"videoId\":" + createdVideoId + ",\"filePath\":\"raw-videos/replaced-v2.mp4\"}", null);
            assertThat(replaceRes.statusCode()).isEqualTo(200);
            assertThat(objectMapper.readTree(replaceRes.body()).path("data").path("sourceVersion").asInt()).isEqualTo(2);
            assertThat(objectMapper.readTree(replaceRes.body()).path("data").path("activeHlsVersion").asInt()).isEqualTo(1);

            // Internal access endpoint verifies ownership & visibility
            assertThat(send("GET", "/internal/videos/" + createdVideoId + "/access?userId=4&roleId=1", null, null, null).statusCode()).isEqualTo(401);
            HttpResponse<String> accessOwner = send("GET", "/internal/videos/" + createdVideoId + "/access?userId=4&roleId=1",
                    null, null, Map.of(InternalServiceTokenFilter.INTERNAL_TOKEN_HEADER, internalSecret));
            assertThat(accessOwner.statusCode()).isEqualTo(200);
            assertThat(objectMapper.readTree(accessOwner.body()).path("data").path("canManage").asBoolean()).isTrue();

            // 7. Delete disables playback, emits VideoDeleted.v1, and rejects late transcode results
            assertThat(send("DELETE", "/video/" + createdVideoId, admin5Token, null, null).statusCode()).isEqualTo(200);
            Integer deletedOutbox = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM video_outbox_event WHERE aggregate_id = ? AND event_type = 'VideoDeleted.v1'",
                    Integer.class, String.valueOf(createdVideoId));
            assertThat(deletedOutbox).isEqualTo(1);

            // Late transcode completion for v2 must NOT revive the deleted video
            videoEventConsumer.handleTranscodeCompleted(
                    "{\"eventId\":\"" + UUID.randomUUID() + "\",\"videoId\":" + createdVideoId + ",\"sourceVersion\":2}");
            assertThat(objectMapper.readTree(send("GET", "/video/getVideoById?videoId=" + createdVideoId, admin5Token, null, null).body())
                    .path("code").asInt()).isEqualTo(1);
        } finally {
            if (createdVideoId != null) {
                jdbcTemplate.update("DELETE FROM user_favorite_projection WHERE video_id = ?", createdVideoId);
                jdbcTemplate.update("DELETE FROM video_outbox_event WHERE aggregate_id = ?", String.valueOf(createdVideoId));
                jdbcTemplate.update("DELETE FROM video WHERE video_id = ?", createdVideoId);
            }
            if (uploadId != null) {
                jdbcTemplate.update("DELETE FROM media_upload_asset WHERE upload_id = ?", uploadId);
            }
            if (videoHlsDir != null && Files.exists(videoHlsDir.getParent())) {
                try (var stream = Files.walk(videoHlsDir.getParent())) {
                    stream.sorted(Comparator.reverseOrder()).forEach(p -> {
                        try {
                            Files.deleteIfExists(p);
                        } catch (Exception ignored) {
                        }
                    });
                }
            }
        }
    }
}
