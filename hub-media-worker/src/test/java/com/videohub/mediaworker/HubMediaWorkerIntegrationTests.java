package com.videohub.mediaworker;

import com.videohub.mediaworker.mapper.MediaVariantMapper;
import com.videohub.mediaworker.mapper.TranscodeJobMapper;
import com.videohub.mediaworker.pojo.MediaVariant;
import com.videohub.mediaworker.pojo.TranscodeJob;
import com.videohub.mediaworker.service.FfmpegTranscodeEngine;
import com.videohub.mediaworker.service.MediaCleanupService;
import com.videohub.mediaworker.service.TranscodeWorkerService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = {
        "spring.config.additional-location=optional:file:${user.home}/.videohub/cloud/services/hub-media-worker.properties",
        "videohub.kafka.listeners.enabled=false",
        "videohub.worker.scheduler-enabled=false",
        "videohub.oss.access-key-id=",
        "videohub.oss.access-key-secret="
})
class HubMediaWorkerIntegrationTests {

    @LocalServerPort
    private int port;

    @Autowired
    private TranscodeWorkerService workerService;

    @Autowired
    private MediaCleanupService cleanupService;

    @Autowired
    private FfmpegTranscodeEngine ffmpegEngine;

    @Autowired
    private TranscodeJobMapper jobMapper;

    @Autowired
    private MediaVariantMapper variantMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Value("${videohub.worker.local-hls-root:${java.io.tmpdir}/videohub-hls}")
    private String localHlsRoot;

    @Test
    void healthEndpointDeduplicationLeaseTakeoverRealFfmpegAndTerminalFailureWork() throws Exception {
        // 1. Actuator health endpoint works on worker port
        HttpClient http = HttpClient.newBuilder().build();
        HttpResponse<String> health = http.send(
                HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/actuator/health")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(health.statusCode()).isEqualTo(200);
        assertThat(health.body()).contains("\"status\":\"UP\"");

        Path sampleVideo = Paths.get("..", "Video", "src", "assets", "fire.mp4").normalize().toAbsolutePath();
        if (!Files.isRegularFile(sampleVideo)) {
            sampleVideo = Paths.get("Video", "src", "assets", "fire.mp4").normalize().toAbsolutePath();
        }
        assertThat(Files.isRegularFile(sampleVideo)).isTrue();
        assertThat(ffmpegEngine.isAvailable()).isTrue();

        int testVideoId = 900_000 + (int) (System.currentTimeMillis() % 90_000);
        int failVideoId = testVideoId + 1;
        String escapedSample = sampleVideo.toString().replace("\\", "\\\\");
        String requestPayload = "{\"videoId\":" + testVideoId
                + ",\"sourceVersion\":1,\"profileVersion\":\"hls-480p-1080p-v1\",\"sourceKey\":\"" + escapedSample + "\"}";

        try {
            // 2. Acceptance criterion: sending the exact same request 10 times creates ONLY 1 job
            String firstJobId = null;
            for (int i = 0; i < 10; i++) {
                TranscodeJob job = workerService.registerRequest(requestPayload);
                assertThat(job).isNotNull();
                if (firstJobId == null) {
                    firstJobId = job.getJobId();
                } else {
                    assertThat(job.getJobId()).isEqualTo(firstJobId);
                }
            }
            Integer rowCount = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM transcode_job WHERE video_id = ?", Integer.class, testVideoId);
            assertThat(rowCount).isEqualTo(1);

            // 3. Acceptance criterion: Worker-A claims lease; active lease blocks Worker-B; expired lease allows Worker-B takeover
            TranscodeJob claimedByA = workerService.claimNextJob("worker-A");
            assertThat(claimedByA).isNotNull();
            assertThat(claimedByA.getJobId()).isEqualTo(firstJobId);
            assertThat(claimedByA.getAttempt()).isEqualTo(1);
            assertThat(claimedByA.getLeaseOwner()).isEqualTo("worker-A");

            // While lease is valid, Worker-B cannot steal it
            assertThat(workerService.claimNextJob("worker-B")).isNull();

            // Simulate Worker-A crash -> lease expires
            jdbcTemplate.update(
                    "UPDATE transcode_job SET lease_expires_at = CURRENT_TIMESTAMP - interval '5 minutes' WHERE job_id = ?",
                    firstJobId);

            TranscodeJob claimedByB = workerService.claimNextJob("worker-B");
            assertThat(claimedByB).isNotNull();
            assertThat(claimedByB.getJobId()).isEqualTo(firstJobId);
            assertThat(claimedByB.getAttempt()).isEqualTo(2);
            assertThat(claimedByB.getLeaseOwner()).isEqualTo("worker-B");

            // Stale Worker-A cannot commit completion after losing lease
            assertThat(jobMapper.completeIfLeaseValid(firstJobId, "worker-A", 1)).isEqualTo(0);

            // 4. Worker-B executes real ffprobe + FFmpeg HLS transcoding, verifies all segments, and commits COMPLETED
            boolean succeeded = workerService.executeClaimedJob(claimedByB, "worker-B");
            assertThat(succeeded).isTrue();

            TranscodeJob completed = jobMapper.findByJobId(firstJobId);
            assertThat(completed.getStatus()).isEqualTo("COMPLETED");

            List<MediaVariant> variants = variantMapper.findByJobAndAttempt(firstJobId, 2);
            assertThat(variants).hasSize(2);
            assertThat(variants).allSatisfy(v -> {
                assertThat(v.getWidth()).isGreaterThan(0);
                assertThat(v.getHeight()).isGreaterThan(0);
                assertThat(v.getSegmentCount()).isGreaterThan(0);
                assertThat(v.getStatus()).isEqualTo("READY");
            });

            Path publishedDir = Path.of(localHlsRoot, String.valueOf(testVideoId), "v1");
            assertThat(Files.isRegularFile(publishedDir.resolve("master.m3u8"))).isTrue();
            assertThat(Files.isRegularFile(publishedDir.resolve("480p/index.m3u8"))).isTrue();
            assertThat(Files.isRegularFile(publishedDir.resolve("480p/seg_000.ts"))).isTrue();
            assertThat(Files.isRegularFile(publishedDir.resolve("1080p/index.m3u8"))).isTrue();
            assertThat(Files.isRegularFile(publishedDir.resolve("1080p/seg_000.ts"))).isTrue();

            // 5. Retries exhausted -> transitions to terminal FAILED only on final attempt
            String failPayload = "{\"videoId\":" + failVideoId
                    + ",\"sourceVersion\":1,\"profileVersion\":\"hls-480p-1080p-v1\",\"sourceKey\":\"raw-videos/does-not-exist.mp4\"}";
            TranscodeJob failJob = workerService.registerRequest(failPayload);
            for (int attempt = 1; attempt <= 3; attempt++) {
                TranscodeJob claimed = workerService.claimNextJob("worker-fail");
                assertThat(claimed).isNotNull();
                assertThat(claimed.getAttempt()).isEqualTo(attempt);
                assertThat(workerService.executeClaimedJob(claimed, "worker-fail")).isFalse();
                TranscodeJob after = jobMapper.findByJobId(failJob.getJobId());
                if (attempt < 3) {
                    assertThat(after.getStatus()).isEqualTo("PENDING");
                } else {
                    assertThat(after.getStatus()).isEqualTo("FAILED");
                    assertThat(after.getFailureStage()).isEqualTo("DOWNLOAD");
                    assertThat(after.getErrorCode()).isEqualTo("SOURCE_NOT_FOUND");
                }
            }

            // 6. Cleanup request registers idempotently with grace period
            String cleanupEventId = UUID.randomUUID().toString();
            String cleanupPayload = "{\"eventId\":\"" + cleanupEventId + "\",\"videoId\":" + testVideoId
                    + ",\"oldVersion\":1,\"objectPrefix\":\"media/hls/" + testVideoId + "/v1/\"}";
            cleanupService.registerCleanupRequest(cleanupPayload);
            cleanupService.registerCleanupRequest(cleanupPayload);
            Integer cleanupRows = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM media_cleanup_task WHERE event_id = ?", Integer.class, cleanupEventId);
            assertThat(cleanupRows).isEqualTo(1);
        } finally {
            jdbcTemplate.update("DELETE FROM media_cleanup_task WHERE video_id IN (?, ?)", testVideoId, failVideoId);
            jdbcTemplate.update("DELETE FROM transcode_job WHERE video_id IN (?, ?)", testVideoId, failVideoId);
            Path publishedDir = Path.of(localHlsRoot, String.valueOf(testVideoId));
            if (Files.exists(publishedDir)) {
                try (var walk = Files.walk(publishedDir)) {
                    walk.sorted(Comparator.reverseOrder()).forEach(p -> {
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
