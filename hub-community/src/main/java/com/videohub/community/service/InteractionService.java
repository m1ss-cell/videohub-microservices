package com.videohub.community.service;

import com.videohub.community.mapper.InteractionMapper;
import com.videohub.community.pojo.CommunityContracts.InteractionRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

@Service
public class InteractionService {

    private final InteractionMapper interactionMapper;
    private final CommunityOutboxService outboxService;
    private final String interactionChangedTopic;
    private final String favoriteChangedTopic;

    public InteractionService(
            InteractionMapper interactionMapper,
            CommunityOutboxService outboxService,
            @Value("${videohub.kafka.topics.interaction-changed:videohub.community.interaction.changed}") String interactionChangedTopic,
            @Value("${videohub.kafka.topics.favorite-changed:videohub.favorite.changed}") String favoriteChangedTopic) {
        this.interactionMapper = interactionMapper;
        this.outboxService = outboxService;
        this.interactionChangedTopic = interactionChangedTopic;
        this.favoriteChangedTopic = favoriteChangedTopic;
    }

    public Map<String, Object> getInteractionStatus(Integer videoId, Integer userId) {
        long likeCount = videoId == null ? 0L : interactionMapper.countByVideoAndType(videoId, "LIKE");
        long favoriteCount = videoId == null ? 0L : interactionMapper.countByVideoAndType(videoId, "FAVORITE");
        boolean liked = videoId != null && userId != null
                && interactionMapper.existsInteraction(videoId, userId, "LIKE") > 0;
        boolean favorited = videoId != null && userId != null
                && interactionMapper.existsInteraction(videoId, userId, "FAVORITE") > 0;

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("liked", liked);
        res.put("favorited", favorited);
        res.put("likeCount", likeCount);
        res.put("favoriteCount", favoriteCount);
        return res;
    }

    @Transactional
    public Map<String, Object> toggleInteraction(InteractionRequest req) {
        if (req == null || req.getVideoId() == null || req.getUserId() == null || req.getType() == null) {
            throw new IllegalArgumentException("互动参数不完整");
        }
        String type = req.getType().trim().toUpperCase(Locale.ROOT);
        if ("SHARE".equals(type)) {
            outboxService.enqueue(
                    interactionChangedTopic,
                    "VideoInteractionChanged.v1",
                    String.valueOf(req.getVideoId()),
                    "share:" + req.getVideoId() + ":" + req.getUserId() + ":" + System.nanoTime(),
                    Map.of("videoId", req.getVideoId(), "userId", req.getUserId(), "type", "SHARE", "delta", 1)
            );
            Map<String, Object> status = getInteractionStatus(req.getVideoId(), req.getUserId());
            status.put("shared", true);
            return status;
        }
        if ("LIKE".equals(type)) {
            boolean exists = interactionMapper.existsInteraction(req.getVideoId(), req.getUserId(), "LIKE") > 0;
            return exists ? removeLike(req.getVideoId(), req.getUserId()) : setLike(req.getVideoId(), req.getUserId());
        }
        if ("FAVORITE".equals(type)) {
            boolean exists = interactionMapper.existsInteraction(req.getVideoId(), req.getUserId(), "FAVORITE") > 0;
            return exists ? removeFavorite(req.getVideoId(), req.getUserId()) : setFavorite(req.getVideoId(), req.getUserId());
        }
        throw new IllegalArgumentException("不支持的互动类型: " + type);
    }

    @Transactional
    public Map<String, Object> setLike(Integer videoId, Integer userId) {
        int inserted = interactionMapper.insertInteraction(videoId, userId, "LIKE");
        if (inserted == 1) {
            long version = System.currentTimeMillis();
            outboxService.enqueue(
                    interactionChangedTopic,
                    "VideoInteractionChanged.v1",
                    String.valueOf(videoId),
                    "like-add:" + videoId + ":" + userId + ":" + version,
                    Map.of("videoId", videoId, "userId", userId, "type", "LIKE", "delta", 1, "eventVersion", version)
            );
        }
        return getInteractionStatus(videoId, userId);
    }

    @Transactional
    public Map<String, Object> removeLike(Integer videoId, Integer userId) {
        int deleted = interactionMapper.deleteInteraction(videoId, userId, "LIKE");
        if (deleted == 1) {
            long version = System.currentTimeMillis();
            outboxService.enqueue(
                    interactionChangedTopic,
                    "VideoInteractionChanged.v1",
                    String.valueOf(videoId),
                    "like-del:" + videoId + ":" + userId + ":" + version,
                    Map.of("videoId", videoId, "userId", userId, "type", "LIKE", "delta", -1, "eventVersion", version)
            );
        }
        return getInteractionStatus(videoId, userId);
    }

    @Transactional
    public Map<String, Object> setFavorite(Integer videoId, Integer userId) {
        int inserted = interactionMapper.insertInteraction(videoId, userId, "FAVORITE");
        if (inserted == 1) {
            long version = System.currentTimeMillis();
            outboxService.enqueue(
                    favoriteChangedTopic,
                    "FavoriteChanged.v1",
                    videoId + ":" + userId,
                    "fav-add:" + videoId + ":" + userId + ":" + version,
                    Map.of("videoId", videoId, "userId", userId, "action", "ADD", "eventVersion", version)
            );
            outboxService.enqueue(
                    interactionChangedTopic,
                    "VideoInteractionChanged.v1",
                    String.valueOf(videoId),
                    "fav-stat-add:" + videoId + ":" + userId + ":" + version,
                    Map.of("videoId", videoId, "userId", userId, "type", "FAVORITE", "delta", 1, "eventVersion", version)
            );
        }
        return getInteractionStatus(videoId, userId);
    }

    @Transactional
    public Map<String, Object> removeFavorite(Integer videoId, Integer userId) {
        int deleted = interactionMapper.deleteInteraction(videoId, userId, "FAVORITE");
        if (deleted == 1) {
            long version = System.currentTimeMillis();
            outboxService.enqueue(
                    favoriteChangedTopic,
                    "FavoriteChanged.v1",
                    videoId + ":" + userId,
                    "fav-del:" + videoId + ":" + userId + ":" + version,
                    Map.of("videoId", videoId, "userId", userId, "action", "REMOVE", "eventVersion", version)
            );
            outboxService.enqueue(
                    interactionChangedTopic,
                    "VideoInteractionChanged.v1",
                    String.valueOf(videoId),
                    "fav-stat-del:" + videoId + ":" + userId + ":" + version,
                    Map.of("videoId", videoId, "userId", userId, "type", "FAVORITE", "delta", -1, "eventVersion", version)
            );
        }
        return getInteractionStatus(videoId, userId);
    }
}
