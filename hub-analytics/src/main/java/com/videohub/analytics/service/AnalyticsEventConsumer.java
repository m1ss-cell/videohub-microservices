package com.videohub.analytics.service;

import com.videohub.analytics.mapper.AnalyticsMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDate;

/**
 * Idempotent Kafka event consumer for hub-analytics.
 * Deduplication (consumer_group, event_id) and aggregation commit in the SAME transaction.
 */
@Service
public class AnalyticsEventConsumer {
    private static final Logger LOGGER = LoggerFactory.getLogger(AnalyticsEventConsumer.class);

    private final AnalyticsMapper analyticsMapper;
    private final ObjectMapper objectMapper;
    private final String consumerGroup;

    public AnalyticsEventConsumer(
            AnalyticsMapper analyticsMapper,
            ObjectMapper objectMapper,
            @Value("${spring.kafka.consumer.group-id:hub-analytics}") String consumerGroup) {
        this.analyticsMapper = analyticsMapper;
        this.objectMapper = objectMapper;
        this.consumerGroup = consumerGroup;
    }

    @KafkaListener(topics = "${videohub.kafka.topics.comment-approved:videohub.community.comment.approved}", autoStartup = "${videohub.kafka.listeners.enabled:true}")
    public void onCommentApproved(String payload) {
        handleCommentApproved(payload);
    }

    @KafkaListener(topics = "${videohub.kafka.topics.scrolling-approved:videohub.community.scrolling.approved}", autoStartup = "${videohub.kafka.listeners.enabled:true}")
    public void onScrollingApproved(String payload) {
        handleScrollingApproved(payload);
    }

    @KafkaListener(topics = "${videohub.kafka.topics.interaction-changed:videohub.community.interaction.changed}", autoStartup = "${videohub.kafka.listeners.enabled:true}")
    public void onInteractionChanged(String payload) {
        handleInteractionChanged(payload);
    }

    @KafkaListener(topics = "${videohub.kafka.topics.follow-changed:videohub.follow.changed}", autoStartup = "${videohub.kafka.listeners.enabled:true}")
    public void onFollowChanged(String payload) {
        handleFollowChanged(payload);
    }

    @KafkaListener(topics = "${videohub.kafka.topics.video-deleted:videohub.video.deleted}", autoStartup = "${videohub.kafka.listeners.enabled:true}")
    public void onVideoDeleted(String payload) {
        handleVideoDeleted(payload);
    }

    @Transactional
    public boolean handleCommentApproved(String payload) {
        JsonNode node = objectMapper.readTree(payload);
        if (!claimEvent(node, "CommentApproved.v1")) return false;
        Integer videoId = asInt(node, "videoId");
        if (videoId == null) return false;
        analyticsMapper.incrementDailyComment(videoId, resolveStatDate(node));
        analyticsMapper.adjustCurrentStats(videoId, 0, 0, 0, 1, 0);
        return true;
    }

    @Transactional
    public boolean handleScrollingApproved(String payload) {
        JsonNode node = objectMapper.readTree(payload);
        if (!claimEvent(node, "ScrollingApproved.v1")) return false;
        Integer videoId = asInt(node, "videoId");
        if (videoId == null) return false;
        analyticsMapper.incrementDailyDanmaku(videoId, resolveStatDate(node));
        analyticsMapper.adjustCurrentStats(videoId, 0, 0, 0, 0, 1);
        return true;
    }

    @Transactional
    public boolean handleInteractionChanged(String payload) {
        JsonNode node = objectMapper.readTree(payload);
        if (!claimEvent(node, "VideoInteractionChanged.v1")) return false;
        Integer videoId = asInt(node, "videoId");
        String type = node.path("type").asString("");
        int delta = node.path("delta").asInt(0);
        if (videoId == null || delta == 0) return false;

        LocalDate statDate = resolveStatDate(node);
        switch (type.toUpperCase()) {
            case "LIKE" -> {
                analyticsMapper.adjustDailyInteraction(videoId, statDate, delta, 0, 0);
                analyticsMapper.adjustCurrentStats(videoId, 0, delta, 0, 0, 0);
            }
            case "FAVORITE" -> {
                analyticsMapper.adjustDailyInteraction(videoId, statDate, 0, delta, 0);
                analyticsMapper.adjustCurrentStats(videoId, 0, 0, delta, 0, 0);
            }
            case "SHARE" -> analyticsMapper.adjustDailyInteraction(videoId, statDate, 0, 0, Math.max(0, delta));
            default -> LOGGER.debug("Ignored unknown interaction type {}", type);
        }
        return true;
    }

    @Transactional
    public boolean handleFollowChanged(String payload) {
        JsonNode node = objectMapper.readTree(payload);
        if (!claimEvent(node, "FollowChanged.v1")) return false;
        Integer videoId = asInt(node, "videoId");
        String action = node.path("action").asString("FOLLOW");
        if (videoId != null && "FOLLOW".equalsIgnoreCase(action)) {
            analyticsMapper.incrementDailyFollower(videoId, resolveStatDate(node));
        }
        return true;
    }

    @Transactional
    public boolean handleVideoDeleted(String payload) {
        JsonNode node = objectMapper.readTree(payload);
        if (!claimEvent(node, "VideoDeleted.v1")) return false;
        Integer videoId = asInt(node, "videoId");
        if (videoId != null) {
            analyticsMapper.markVideoDeleted(videoId);
        }
        return true;
    }

    private boolean claimEvent(JsonNode node, String topic) {
        String eventId = node.path("eventId").asString("");
        if (eventId.isBlank()) {
            return true;
        }
        return analyticsMapper.tryClaimEvent(consumerGroup, eventId, topic) == 1;
    }

    private static LocalDate resolveStatDate(JsonNode node) {
        String raw = node.path("statDate").asString("");
        if (!raw.isBlank()) {
            try {
                return LocalDate.parse(raw);
            } catch (Exception ignored) {
            }
        }
        return LocalDate.now();
    }

    private static Integer asInt(JsonNode node, String field) {
        JsonNode v = node.get(field);
        return (v == null || v.isNull()) ? null : v.asInt();
    }
}
