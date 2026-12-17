package com.videohub.analytics.client;

import com.videohub.analytics.config.SecurityConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Component
public class VideoOwnershipClient {
    private static final Logger LOGGER = LoggerFactory.getLogger(VideoOwnershipClient.class);

    private final RestClient restClient;
    private final ObjectMapper objectMapper;

    public record VideoAccess(boolean exists, boolean deleted, Integer uploaderId, boolean canManage, boolean verified) {
    }

    public VideoOwnershipClient(
            ObjectMapper objectMapper,
            @Value("${videohub.internal.video-service-url:http://127.0.0.1:8082}") String videoServiceUrl,
            @Value("${videohub.internal.shared-secret}") String internalSecret) {
        this.objectMapper = objectMapper;
        this.restClient = RestClient.builder()
                .baseUrl(videoServiceUrl)
                .defaultHeader(SecurityConfig.INTERNAL_TOKEN_HEADER, internalSecret)
                .build();
    }

    public VideoAccess verifyAccess(Integer videoId, Integer userId, Integer roleId) {
        try {
            String uri = "/internal/videos/" + videoId + "/access?userId=" + userId
                    + (roleId != null ? "&roleId=" + roleId : "");
            String body = restClient.get().uri(uri).retrieve().body(String.class);
            if (body == null || body.isBlank()) {
                return new VideoAccess(false, false, null, false, false);
            }
            JsonNode data = objectMapper.readTree(body).path("data");
            return new VideoAccess(
                    data.path("exists").asBoolean(false),
                    data.path("deleted").asBoolean(false),
                    data.path("uploaderId").isInt() ? data.path("uploaderId").asInt() : null,
                    data.path("canManage").asBoolean(false),
                    true
            );
        } catch (Exception e) {
            LOGGER.warn("Failed to verify video {} ownership with hub-video: {}", videoId, e.getMessage());
            return new VideoAccess(false, false, null, false, false);
        }
    }
}
