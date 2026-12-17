package com.videohub.community.client;

import com.videohub.community.config.SecurityConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Verifies video existence, visibility, and ownership via hub-video GET /internal/videos/{id}/access.
 * Fails closed on sensitive operations when hub-video is unreachable.
 */
@Component
public class VideoAccessClient {
    private static final Logger LOGGER = LoggerFactory.getLogger(VideoAccessClient.class);

    private final RestClient restClient;
    private final ObjectMapper objectMapper;

    public record VideoAccessInfo(
            boolean exists,
            boolean deleted,
            Integer videoId,
            Integer uploaderId,
            Integer status,
            boolean visible,
            boolean canManage,
            boolean verified
    ) {
    }

    public VideoAccessClient(
            ObjectMapper objectMapper,
            @Value("${videohub.internal.video-service-url:http://127.0.0.1:8082}") String videoServiceUrl,
            @Value("${videohub.internal.shared-secret}") String internalSecret) {
        this.objectMapper = objectMapper;
        this.restClient = RestClient.builder()
                .baseUrl(videoServiceUrl)
                .defaultHeader(SecurityConfig.INTERNAL_TOKEN_HEADER, internalSecret)
                .build();
    }

    public VideoAccessInfo checkAccess(Integer videoId, Integer userId, Integer roleId) {
        if (videoId == null) {
            return new VideoAccessInfo(false, false, null, null, null, false, false, true);
        }
        try {
            String uri = "/internal/videos/" + videoId + "/access"
                    + (userId != null ? "?userId=" + userId + (roleId != null ? "&roleId=" + roleId : "") : "");
            String body = restClient.get().uri(uri).retrieve().body(String.class);
            if (body == null || body.isBlank()) {
                return unavailable(videoId);
            }
            JsonNode data = objectMapper.readTree(body).path("data");
            return new VideoAccessInfo(
                    data.path("exists").asBoolean(false),
                    data.path("deleted").asBoolean(false),
                    videoId,
                    data.path("uploaderId").isInt() ? data.path("uploaderId").asInt() : null,
                    data.path("status").isInt() ? data.path("status").asInt() : null,
                    data.path("visible").asBoolean(false),
                    data.path("canManage").asBoolean(false),
                    true
            );
        } catch (Exception e) {
            LOGGER.warn("Failed to verify video {} access from hub-video: {}", videoId, e.getMessage());
            return unavailable(videoId);
        }
    }

    private static VideoAccessInfo unavailable(Integer videoId) {
        return new VideoAccessInfo(false, false, videoId, null, null, false, false, false);
    }
}
