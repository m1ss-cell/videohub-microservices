package com.videohub.community.service;

import com.videohub.community.mapper.CommentMapper;
import com.videohub.community.mapper.CommunitySupportMapper;
import com.videohub.community.mapper.InteractionMapper;
import com.videohub.community.mapper.ScrollingMapper;
import com.videohub.community.pojo.Message;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Consumes VideoDeleted.v1 (to clean up comments, danmaku, and interactions)
 * and CooperationChanged.v1 (to deliver deduplicated private message notifications).
 */
@Service
public class CommunityEventConsumer {
    private static final Logger LOGGER = LoggerFactory.getLogger(CommunityEventConsumer.class);

    private final CommentMapper commentMapper;
    private final ScrollingMapper scrollingMapper;
    private final InteractionMapper interactionMapper;
    private final CommunitySupportMapper supportMapper;
    private final MessageService messageService;
    private final ObjectMapper objectMapper;

    public CommunityEventConsumer(
            CommentMapper commentMapper,
            ScrollingMapper scrollingMapper,
            InteractionMapper interactionMapper,
            CommunitySupportMapper supportMapper,
            MessageService messageService,
            ObjectMapper objectMapper) {
        this.commentMapper = commentMapper;
        this.scrollingMapper = scrollingMapper;
        this.interactionMapper = interactionMapper;
        this.supportMapper = supportMapper;
        this.messageService = messageService;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = "${videohub.kafka.topics.video-deleted:videohub.video.deleted}", autoStartup = "${videohub.kafka.listeners.enabled:true}")
    public void onVideoDeleted(String payload) {
        handleVideoDeleted(payload);
    }

    @KafkaListener(topics = "${videohub.kafka.topics.cooperation-changed:videohub.business.cooperation.changed}", autoStartup = "${videohub.kafka.listeners.enabled:true}")
    public void onCooperationChanged(String payload) {
        handleCooperationChanged(payload);
    }

    @Transactional
    public void handleVideoDeleted(String payload) {
        JsonNode node = objectMapper.readTree(payload);
        String eventId = node.path("eventId").asString("");
        if (!eventId.isBlank() && supportMapper.tryMarkEventConsumed(eventId, "VideoDeleted.v1") == 0) {
            return;
        }
        Integer videoId = node.path("videoId").isInt() ? node.path("videoId").asInt() : null;
        if (videoId == null) {
            return;
        }
        commentMapper.deleteByVideoId(videoId);
        scrollingMapper.deleteByVideoId(videoId);
        interactionMapper.deleteByVideoId(videoId);
        LOGGER.info("Cleaned up community records for deleted video {}", videoId);
    }

    @Transactional
    public void handleCooperationChanged(String payload) {
        JsonNode node = objectMapper.readTree(payload);
        Integer requestId = node.path("requestId").isInt() ? node.path("requestId").asInt() : null;
        Integer version = node.path("version").isInt() ? node.path("version").asInt() : 1;
        Integer senderId = node.path("senderId").isInt() ? node.path("senderId").asInt() : null;
        Integer receiverId = node.path("receiverId").isInt() ? node.path("receiverId").asInt() : null;
        String content = node.path("messageContent").asString("");
        if (requestId == null || senderId == null || receiverId == null || content.isBlank()) {
            return;
        }
        // Deduplicate by (requestId, version, receiverId) so replayed events deliver at most one message.
        String dedupKey = "coop:" + requestId + ":v" + version + ":to:" + receiverId;
        int inserted = supportMapper.tryInsertCooperationMessageDedup(dedupKey, requestId, version, receiverId, null);
        if (inserted == 0) {
            return;
        }
        Message msg = messageService.insertSystemNotification(senderId, receiverId, content);
        LOGGER.info("Delivered cooperation notification message {} for {}", msg.getMessageId(), dedupKey);
    }
}
