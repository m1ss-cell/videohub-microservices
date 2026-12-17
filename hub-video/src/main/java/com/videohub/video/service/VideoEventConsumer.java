package com.videohub.video.service;

import com.videohub.video.mapper.ProjectionMapper;
import com.videohub.video.mapper.VideoMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;

/**
 * Consumes transcode status events from hub-media-worker, social relationship projections
 * from hub-community, and view summaries from hub-analytics.
 */
@Service
public class VideoEventConsumer {
    private static final Logger LOGGER = LoggerFactory.getLogger(VideoEventConsumer.class);

    private final VideoMapper videoMapper;
    private final ProjectionMapper projectionMapper;
    private final ObjectMapper objectMapper;

    public VideoEventConsumer(
            VideoMapper videoMapper,
            ProjectionMapper projectionMapper,
            ObjectMapper objectMapper) {
        this.videoMapper = videoMapper;
        this.projectionMapper = projectionMapper;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = "${videohub.kafka.topics.transcode-started:videohub.transcode.started}", autoStartup = "${videohub.kafka.listeners.enabled:true}")
    public void onTranscodeStarted(String message) {
        handleTranscodeStarted(message);
    }

    @KafkaListener(topics = "${videohub.kafka.topics.transcode-completed:videohub.transcode.completed}", autoStartup = "${videohub.kafka.listeners.enabled:true}")
    public void onTranscodeCompleted(String message) {
        handleTranscodeCompleted(message);
    }

    @KafkaListener(topics = "${videohub.kafka.topics.transcode-failed:videohub.transcode.failed}", autoStartup = "${videohub.kafka.listeners.enabled:true}")
    public void onTranscodeFailed(String message) {
        handleTranscodeFailed(message);
    }

    @KafkaListener(topics = "${videohub.kafka.topics.follow-changed:videohub.follow.changed}", autoStartup = "${videohub.kafka.listeners.enabled:true}")
    public void onFollowChanged(String message) {
        handleFollowChanged(message);
    }

    @KafkaListener(topics = "${videohub.kafka.topics.favorite-changed:videohub.favorite.changed}", autoStartup = "${videohub.kafka.listeners.enabled:true}")
    public void onFavoriteChanged(String message) {
        handleFavoriteChanged(message);
    }

    @KafkaListener(topics = "${videohub.kafka.topics.view-summary-updated:videohub.analytics.view-summary}", autoStartup = "${videohub.kafka.listeners.enabled:true}")
    public void onViewSummaryUpdated(String message) {
        handleViewSummaryUpdated(message);
    }

    @Transactional
    public void handleTranscodeStarted(String payload) {
        JsonNode node = objectMapper.readTree(payload);
        if (!claimEventIfPresent(node, "TranscodeStarted.v1")) {
            return;
        }
        Integer videoId = asInt(node, "videoId");
        Integer sourceVersion = asInt(node, "sourceVersion");
        if (videoId == null || sourceVersion == null) {
            return;
        }
        int updated = videoMapper.markTranscodeProcessing(videoId, sourceVersion);
        if (updated == 0) {
            LOGGER.info("Ignored stale or deleted TranscodeStarted.v1 for videoId={}, sourceVersion={}", videoId, sourceVersion);
        }
    }

    @Transactional
    public void handleTranscodeCompleted(String payload) {
        JsonNode node = objectMapper.readTree(payload);
        if (!claimEventIfPresent(node, "TranscodeCompleted.v1")) {
            return;
        }
        Integer videoId = asInt(node, "videoId");
        Integer sourceVersion = asInt(node, "sourceVersion");
        if (videoId == null || sourceVersion == null) {
            return;
        }
        String hls480p = asText(node, "hls480pPath", "/media/hls/" + videoId + "/480p/index.m3u8");
        String hls1080p = asText(node, "hls1080pPath", "/media/hls/" + videoId + "/1080p/index.m3u8");
        String hlsMaster = asText(node, "hlsMasterPath", "/media/hls/" + videoId + "/master.m3u8");

        int updated = videoMapper.publishTranscodeReady(videoId, sourceVersion, hls480p, hls1080p, hlsMaster);
        if (updated == 0) {
            LOGGER.info("Rejected late/stale or deleted TranscodeCompleted.v1 for videoId={}, sourceVersion={}", videoId, sourceVersion);
        }
    }

    @Transactional
    public void handleTranscodeFailed(String payload) {
        JsonNode node = objectMapper.readTree(payload);
        if (!claimEventIfPresent(node, "TranscodeFailed.v1")) {
            return;
        }
        Integer videoId = asInt(node, "videoId");
        Integer sourceVersion = asInt(node, "sourceVersion");
        if (videoId == null || sourceVersion == null) {
            return;
        }
        videoMapper.markTranscodeFailed(videoId, sourceVersion);
    }

    @Transactional
    public void handleFollowChanged(String payload) {
        JsonNode node = objectMapper.readTree(payload);
        if (!claimEventIfPresent(node, "FollowChanged.v1")) {
            return;
        }
        Integer followerId = asInt(node, "followerId");
        Integer followingId = asInt(node, "followingId");
        long version = node.path("eventVersion").asLong(0L);
        String action = node.path("action").asString("");
        if (followerId == null || followingId == null) {
            return;
        }
        if ("UNFOLLOW".equalsIgnoreCase(action)) {
            projectionMapper.deleteFollowIfNotStale(followerId, followingId, version);
        } else {
            projectionMapper.upsertFollow(followerId, followingId, version);
        }
    }

    @Transactional
    public void handleFavoriteChanged(String payload) {
        JsonNode node = objectMapper.readTree(payload);
        if (!claimEventIfPresent(node, "FavoriteChanged.v1")) {
            return;
        }
        Integer userId = asInt(node, "userId");
        Integer videoId = asInt(node, "videoId");
        long version = node.path("eventVersion").asLong(0L);
        String action = node.path("action").asString("");
        if (userId == null || videoId == null) {
            return;
        }
        if ("REMOVE".equalsIgnoreCase(action) || "UNFAVORITE".equalsIgnoreCase(action)) {
            projectionMapper.deleteFavoriteIfNotStale(userId, videoId, version);
        } else {
            projectionMapper.upsertFavorite(userId, videoId, LocalDateTime.now(), version);
        }
    }

    @Transactional
    public void handleViewSummaryUpdated(String payload) {
        JsonNode node = objectMapper.readTree(payload);
        if (!claimEventIfPresent(node, "VideoViewSummaryUpdated.v1")) {
            return;
        }
        Integer videoId = asInt(node, "videoId");
        long totalViews = node.path("totalViews").asLong(-1L);
        if (videoId != null && totalViews >= 0) {
            projectionMapper.upsertViewSummary(videoId, totalViews);
        }
    }

    private boolean claimEventIfPresent(JsonNode node, String topic) {
        String eventId = node.path("eventId").asString("");
        if (eventId.isBlank()) {
            return true;
        }
        return projectionMapper.tryMarkEventConsumed(eventId, topic) == 1;
    }

    private static Integer asInt(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return (value == null || value.isNull()) ? null : value.asInt();
    }

    private static String asText(JsonNode node, String field, String fallback) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull() || value.asString("").isBlank()) {
            return fallback;
        }
        return value.asString();
    }
}
