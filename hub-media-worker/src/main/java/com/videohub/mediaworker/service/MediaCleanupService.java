package com.videohub.mediaworker.service;

import com.videohub.mediaworker.mapper.MediaCleanupMapper;
import com.videohub.mediaworker.mapper.TranscodeJobMapper;
import com.videohub.mediaworker.pojo.MediaCleanupTask;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Handles MediaCleanupRequested.v1 with grace period and active-job reference checks
 * to avoid deleting files still in use.
 */
@Service
public class MediaCleanupService {
    private static final Logger LOGGER = LoggerFactory.getLogger(MediaCleanupService.class);

    private final MediaCleanupMapper cleanupMapper;
    private final TranscodeJobMapper jobMapper;
    private final WorkerOssClient ossClient;
    private final ObjectMapper objectMapper;
    private final long graceSeconds;
    private final boolean schedulerEnabled;

    public MediaCleanupService(
            MediaCleanupMapper cleanupMapper,
            TranscodeJobMapper jobMapper,
            WorkerOssClient ossClient,
            ObjectMapper objectMapper,
            @Value("${videohub.worker.cleanup-grace-seconds:300}") long graceSeconds,
            @Value("${videohub.worker.scheduler-enabled:true}") boolean schedulerEnabled) {
        this.cleanupMapper = cleanupMapper;
        this.jobMapper = jobMapper;
        this.ossClient = ossClient;
        this.objectMapper = objectMapper;
        this.graceSeconds = Math.max(0, graceSeconds);
        this.schedulerEnabled = schedulerEnabled;
    }

    @Transactional
    public void registerCleanupRequest(String payload) {
        JsonNode node = objectMapper.readTree(payload);
        String eventId = node.path("eventId").asString(UUID.randomUUID().toString());
        Integer videoId = node.path("videoId").isInt() ? node.path("videoId").asInt() : null;
        Integer oldVersion = node.path("oldVersion").isInt() ? node.path("oldVersion").asInt() : 0;
        String objectPrefix = node.path("objectPrefix").asString("");
        if (videoId == null || objectPrefix.isBlank()) {
            return;
        }
        MediaCleanupTask task = new MediaCleanupTask();
        task.setCleanupId("cln_" + UUID.randomUUID().toString().replace("-", ""));
        task.setEventId(eventId);
        task.setVideoId(videoId);
        task.setOldVersion(oldVersion);
        task.setObjectPrefix(objectPrefix);
        task.setEligibleAfter(LocalDateTime.now().plusSeconds(graceSeconds));
        cleanupMapper.insertIdempotent(task);
    }

    @Scheduled(fixedDelay = 30000)
    public void processEligibleCleanups() {
        if (!schedulerEnabled) {
            return;
        }
        runEligibleNow();
    }

    public int runEligibleNow() {
        List<MediaCleanupTask> tasks = cleanupMapper.findEligible(20);
        int processed = 0;
        for (MediaCleanupTask task : tasks) {
            if (jobMapper.countActiveJobsReferencingKey(task.getObjectPrefix()) > 0) {
                cleanupMapper.updateStatus(task.getCleanupId(), "SKIPPED");
                LOGGER.info("Skipped cleanup {} because active transcode job references {}",
                        task.getCleanupId(), task.getObjectPrefix());
                continue;
            }
            try {
                ossClient.deletePrefix(task.getObjectPrefix());
                cleanupMapper.updateStatus(task.getCleanupId(), "COMPLETED");
                processed++;
            } catch (Exception e) {
                cleanupMapper.updateStatus(task.getCleanupId(), "FAILED");
                LOGGER.warn("Cleanup {} failed for prefix {}: {}",
                        task.getCleanupId(), task.getObjectPrefix(), e.getMessage());
            }
        }
        return processed;
    }
}
