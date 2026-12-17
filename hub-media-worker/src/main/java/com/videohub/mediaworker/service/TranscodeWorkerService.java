package com.videohub.mediaworker.service;

import com.videohub.mediaworker.mapper.MediaVariantMapper;
import com.videohub.mediaworker.mapper.TranscodeJobMapper;
import com.videohub.mediaworker.pojo.MediaVariant;
import com.videohub.mediaworker.pojo.TranscodeJob;
import com.videohub.mediaworker.service.FfmpegTranscodeEngine.MediaProbeResult;
import com.videohub.mediaworker.service.FfmpegTranscodeEngine.VariantOutput;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.InetAddress;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

/**
 * Lease-based transcode job coordinator and executor.
 * Never resets transcode status globally on startup; other instances only take over expired leases.
 */
@Service
public class TranscodeWorkerService {
    private static final Logger LOGGER = LoggerFactory.getLogger(TranscodeWorkerService.class);

    private final TranscodeJobMapper jobMapper;
    private final MediaVariantMapper variantMapper;
    private final FfmpegTranscodeEngine ffmpegEngine;
    private final WorkerOssClient ossClient;
    private final TranscodeEventPublisher eventPublisher;
    private final ObjectMapper objectMapper;

    private final String defaultWorkerId;
    private final int maxAttempts;
    private final long leaseSeconds;
    private final long renewIntervalMs;
    private final Path workDir;
    private final Path localHlsRoot;
    private final boolean schedulerEnabled;

    private final Semaphore concurrencySlots;
    private final ExecutorService workerPool;
    private final ScheduledExecutorService leaseRenewer;

    public TranscodeWorkerService(
            TranscodeJobMapper jobMapper,
            MediaVariantMapper variantMapper,
            FfmpegTranscodeEngine ffmpegEngine,
            WorkerOssClient ossClient,
            TranscodeEventPublisher eventPublisher,
            ObjectMapper objectMapper,
            @Value("${videohub.worker.concurrency:2}") int concurrency,
            @Value("${videohub.worker.max-attempts:3}") int maxAttempts,
            @Value("${videohub.worker.lease-seconds:120}") long leaseSeconds,
            @Value("${videohub.worker.renew-interval-ms:30000}") long renewIntervalMs,
            @Value("${videohub.worker.work-dir:${java.io.tmpdir}/videohub-worker-work}") String workDir,
            @Value("${videohub.worker.local-hls-root:${java.io.tmpdir}/videohub-hls}") String localHlsRoot,
            @Value("${videohub.worker.scheduler-enabled:true}") boolean schedulerEnabled) {
        this.jobMapper = jobMapper;
        this.variantMapper = variantMapper;
        this.ffmpegEngine = ffmpegEngine;
        this.ossClient = ossClient;
        this.eventPublisher = eventPublisher;
        this.objectMapper = objectMapper;
        this.defaultWorkerId = buildWorkerId();
        this.maxAttempts = Math.max(1, maxAttempts);
        this.leaseSeconds = Math.max(10, leaseSeconds);
        this.renewIntervalMs = Math.max(2000, renewIntervalMs);
        this.workDir = Path.of(workDir).toAbsolutePath().normalize();
        this.localHlsRoot = Path.of(localHlsRoot).toAbsolutePath().normalize();
        this.schedulerEnabled = schedulerEnabled;
        int safeConcurrency = Math.max(1, concurrency);
        this.concurrencySlots = new Semaphore(safeConcurrency);
        this.workerPool = Executors.newFixedThreadPool(safeConcurrency, r -> {
            Thread t = new Thread(r, "media-transcode-worker");
            t.setDaemon(true);
            return t;
        });
        this.leaseRenewer = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "media-lease-renewer");
            t.setDaemon(true);
            return t;
        });
    }

    @Transactional
    public TranscodeJob registerRequest(String payload) {
        JsonNode node = objectMapper.readTree(payload);
        Integer videoId = node.path("videoId").isInt() ? node.path("videoId").asInt() : null;
        Integer sourceVersion = node.path("sourceVersion").isInt() ? node.path("sourceVersion").asInt() : null;
        String sourceKey = node.path("sourceKey").asString("");
        String profileVersion = node.path("profileVersion").asString("hls-480p-1080p-v1");

        if (videoId == null || sourceVersion == null || sourceKey.isBlank()) {
            throw new IllegalArgumentException("Invalid TranscodeRequested.v1 payload: missing required fields");
        }

        TranscodeJob job = new TranscodeJob();
        job.setJobId("job_" + UUID.randomUUID().toString().replace("-", ""));
        job.setVideoId(videoId);
        job.setSourceVersion(sourceVersion);
        job.setProfileVersion(profileVersion);
        job.setSourceKey(sourceKey);
        job.setMaxAttempts(maxAttempts);

        jobMapper.insertIdempotent(job);
        return jobMapper.findByUniqueKey(videoId, sourceVersion, profileVersion);
    }

    @Scheduled(fixedDelayString = "${videohub.worker.poll-interval-ms:2000}")
    public void pollAndDispatch() {
        if (!schedulerEnabled) {
            return;
        }
        while (concurrencySlots.tryAcquire()) {
            TranscodeJob claimed = claimNextJob(defaultWorkerId);
            if (claimed == null) {
                concurrencySlots.release();
                return;
            }
            workerPool.submit(() -> {
                try {
                    executeClaimedJob(claimed, defaultWorkerId);
                } finally {
                    concurrencySlots.release();
                }
            });
        }
    }

    public TranscodeJob claimNextJob(String workerId) {
        LocalDateTime leaseExpiresAt = LocalDateTime.now().plusSeconds(leaseSeconds);
        return jobMapper.claimNextLease(workerId, leaseExpiresAt);
    }

    public boolean executeClaimedJob(TranscodeJob job, String workerId) {
        if (job == null) {
            return false;
        }
        eventPublisher.publishStarted(job);

        ScheduledFuture<?> renewFuture = leaseRenewer.scheduleAtFixedRate(() -> {
            try {
                int renewed = jobMapper.renewLease(
                        job.getJobId(), workerId, job.getAttempt(), LocalDateTime.now().plusSeconds(leaseSeconds));
                if (renewed == 0) {
                    LOGGER.warn("Lease renewal lost for job {} attempt {} owner {}",
                            job.getJobId(), job.getAttempt(), workerId);
                }
            } catch (Exception e) {
                LOGGER.warn("Lease renewal error for job {}: {}", job.getJobId(), e.getMessage());
            }
        }, renewIntervalMs, renewIntervalMs, TimeUnit.MILLISECONDS);

        Path attemptDir = workDir.resolve(String.valueOf(job.getVideoId()))
                .resolve("v" + job.getSourceVersion())
                .resolve("attempt_" + job.getAttempt());
        String stage = "DOWNLOAD";
        try {
            Files.createDirectories(attemptDir);
            Path sourceFile = obtainSourceFile(job.getSourceKey(), attemptDir.resolve("source.mp4"));
            if (sourceFile == null) {
                return handleFailure(job, workerId, stage, "SOURCE_NOT_FOUND",
                        "Unable to download source object: " + job.getSourceKey());
            }

            stage = "PROBE";
            MediaProbeResult probe = ffmpegEngine.probe(sourceFile);

            stage = "TRANSCODE";
            List<VariantOutput> outputs = ffmpegEngine.transcodeToHls(sourceFile, attemptDir, probe);

            stage = "PUBLISH";
            Path targetLocalDir = localHlsRoot.resolve(String.valueOf(job.getVideoId()))
                    .resolve("v" + job.getSourceVersion());
            List<MediaVariant> persistedVariants = new ArrayList<>();
            for (VariantOutput out : outputs) {
                String ossPrefix = "media/hls/" + job.getVideoId() + "/v" + job.getSourceVersion() + "/" + out.quality() + "/";
                if (ossClient.isConfigured()) {
                    uploadDirectoryToOss(out.outputDir(), ossPrefix);
                }
                copyDirectory(out.outputDir(), targetLocalDir.resolve(out.quality()));

                MediaVariant variant = new MediaVariant();
                variant.setJobId(job.getJobId());
                variant.setVideoId(job.getVideoId());
                variant.setSourceVersion(job.getSourceVersion());
                variant.setAttempt(job.getAttempt());
                variant.setQuality(out.quality());
                variant.setWidth(out.width());
                variant.setHeight(out.height());
                variant.setPlaylistKey(ossPrefix + "index.m3u8");
                variant.setSegmentCount(out.segmentCount());
                variant.setStatus("READY");
                variantMapper.upsert(variant);
                persistedVariants.add(variant);
            }
            Path masterFile = attemptDir.resolve("master.m3u8");
            if (ossClient.isConfigured()) {
                ossClient.uploadLocalFile(
                        "media/hls/" + job.getVideoId() + "/v" + job.getSourceVersion() + "/master.m3u8",
                        masterFile,
                        "application/vnd.apple.mpegurl");
            }
            Files.createDirectories(targetLocalDir);
            Files.copy(masterFile, targetLocalDir.resolve("master.m3u8"), StandardCopyOption.REPLACE_EXISTING);

            // Only the valid lease holder may commit COMPLETED and emit TranscodeCompleted.v1.
            int committed = jobMapper.completeIfLeaseValid(job.getJobId(), workerId, job.getAttempt());
            if (committed == 0) {
                LOGGER.warn("Lease expired or overtaken before commit for job {} attempt {} owner {}; suppressing completion event",
                        job.getJobId(), job.getAttempt(), workerId);
                return false;
            }
            eventPublisher.publishCompleted(job, persistedVariants);
            LOGGER.info("Completed transcode job {} (video={}, v={}, attempt={})",
                    job.getJobId(), job.getVideoId(), job.getSourceVersion(), job.getAttempt());
            return true;
        } catch (Exception e) {
            return handleFailure(job, workerId, stage, e.getClass().getSimpleName(),
                    e.getMessage() == null ? "Transcode error" : e.getMessage());
        } finally {
            renewFuture.cancel(false);
            deleteDirectoryQuietly(attemptDir);
        }
    }

    private boolean handleFailure(TranscodeJob job, String workerId, String stage, String errorCode, String message) {
        String truncated = message.length() > 500 ? message.substring(0, 500) : message;
        int updated = jobMapper.failAttemptIfLeaseValid(
                job.getJobId(), workerId, job.getAttempt(), stage, errorCode, truncated);
        if (updated == 1 && job.getAttempt() >= job.getMaxAttempts()) {
            // Emit terminal TranscodeFailed.v1 ONLY when retries are exhausted.
            eventPublisher.publishFailed(job, stage, errorCode, truncated);
        }
        LOGGER.warn("Transcode attempt failed: job={}, attempt={}/{}, stage={}, code={}, msg={}",
                job.getJobId(), job.getAttempt(), job.getMaxAttempts(), stage, errorCode, truncated);
        return false;
    }

    private Path obtainSourceFile(String sourceKey, Path targetFile) throws IOException {
        if (sourceKey == null || sourceKey.isBlank()) {
            return null;
        }
        if (ossClient.isConfigured() && ossClient.downloadObjectToFile(sourceKey, targetFile)) {
            return targetFile;
        }
        Path maybeLocal = Path.of(sourceKey);
        if (Files.isRegularFile(maybeLocal) && Files.size(maybeLocal) > 0) {
            Files.copy(maybeLocal, targetFile, StandardCopyOption.REPLACE_EXISTING);
            return targetFile;
        }
        return null;
    }

    private void uploadDirectoryToOss(Path localDir, String ossPrefix) throws IOException {
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(localDir)) {
            for (Path entry : stream) {
                if (!Files.isRegularFile(entry)) continue;
                String name = entry.getFileName().toString();
                String contentType = name.endsWith(".m3u8") ? "application/vnd.apple.mpegurl" : "video/mp2t";
                ossClient.uploadLocalFile(ossPrefix + name, entry, contentType);
            }
        }
    }

    private static void copyDirectory(Path src, Path dst) throws IOException {
        Files.createDirectories(dst);
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(src)) {
            for (Path entry : stream) {
                if (Files.isRegularFile(entry)) {
                    Files.copy(entry, dst.resolve(entry.getFileName()), StandardCopyOption.REPLACE_EXISTING);
                }
            }
        }
    }

    private static void deleteDirectoryQuietly(Path dir) {
        if (dir == null || !Files.exists(dir)) {
            return;
        }
        try (Stream<Path> walk = Files.walk(dir)) {
            walk.sorted(Comparator.reverseOrder()).forEach(p -> {
                try {
                    Files.deleteIfExists(p);
                } catch (IOException ignored) {
                }
            });
        } catch (IOException ignored) {
        }
    }

    private static String buildWorkerId() {
        String host = "worker";
        try {
            host = InetAddress.getLocalHost().getHostName();
        } catch (Exception ignored) {
        }
        return host + "-" + UUID.randomUUID().toString().substring(0, 8);
    }

    @PreDestroy
    void shutdown() {
        leaseRenewer.shutdownNow();
        workerPool.shutdownNow();
    }
}
