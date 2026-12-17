package com.videohub.community.service;

import com.videohub.community.mapper.FollowMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class FollowService {

    private final FollowMapper followMapper;
    private final CommunityOutboxService outboxService;
    private final String followChangedTopic;

    public FollowService(
            FollowMapper followMapper,
            CommunityOutboxService outboxService,
            @Value("${videohub.kafka.topics.follow-changed:videohub.follow.changed}") String followChangedTopic) {
        this.followMapper = followMapper;
        this.outboxService = outboxService;
        this.followChangedTopic = followChangedTopic;
    }

    public List<Integer> getFollower(Integer userId) {
        if (userId == null) {
            return List.of();
        }
        return followMapper.getFollower(userId);
    }

    public List<Integer> getFollowing(Integer userId) {
        if (userId == null) {
            return List.of();
        }
        return followMapper.getFollowing(userId);
    }

    @Transactional
    public boolean setFollow(Integer followerId, Integer followingId, Integer sourceVideoId) {
        int inserted = followMapper.insertFollow(followerId, followingId);
        if (inserted == 1) {
            long version = System.currentTimeMillis();
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("followerId", followerId);
            payload.put("followingId", followingId);
            payload.put("action", "FOLLOW");
            payload.put("eventVersion", version);
            if (sourceVideoId != null) {
                payload.put("videoId", sourceVideoId);
            }
            outboxService.enqueue(
                    followChangedTopic,
                    "FollowChanged.v1",
                    followerId + ":" + followingId,
                    "follow:" + followerId + ":" + followingId + ":" + version,
                    payload
            );
            return true;
        }
        return false;
    }

    @Transactional
    public boolean unFollow(Integer followerId, Integer followingId) {
        int deleted = followMapper.deleteFollow(followerId, followingId);
        if (deleted == 1) {
            long version = System.currentTimeMillis();
            outboxService.enqueue(
                    followChangedTopic,
                    "FollowChanged.v1",
                    followerId + ":" + followingId,
                    "unfollow:" + followerId + ":" + followingId + ":" + version,
                    Map.of(
                            "followerId", followerId,
                            "followingId", followingId,
                            "action", "UNFOLLOW",
                            "eventVersion", version
                    )
            );
            return true;
        }
        return false;
    }
}
