package com.videohub.video.service;

import com.videohub.video.mapper.ProjectionMapper;
import com.videohub.video.security.InternalServiceTokenFilter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;

/**
 * Lazily synchronizes missing author public profiles from hub-user via POST /internal/users/batch.
 */
@Service
public class AuthorProfileSyncService {
    private static final Logger LOGGER = LoggerFactory.getLogger(AuthorProfileSyncService.class);

    private final ProjectionMapper projectionMapper;
    private final RestClient restClient;
    private final ObjectMapper objectMapper;

    public AuthorProfileSyncService(
            ProjectionMapper projectionMapper,
            ObjectMapper objectMapper,
            @Value("${videohub.internal.user-service-url:http://127.0.0.1:8081}") String userServiceUrl,
            @Value("${videohub.internal.shared-secret}") String internalSecret) {
        this.projectionMapper = projectionMapper;
        this.objectMapper = objectMapper;
        this.restClient = RestClient.builder()
                .baseUrl(userServiceUrl)
                .defaultHeader(InternalServiceTokenFilter.INTERNAL_TOKEN_HEADER, internalSecret)
                .build();
    }

    public void ensureAuthorCached(Integer userId) {
        if (userId == null || projectionMapper.hasAuthorProfile(userId) > 0) {
            return;
        }
        try {
            String body = restClient.post()
                    .uri("/internal/users/batch")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("userIds", List.of(userId)))
                    .retrieve()
                    .body(String.class);
            if (body == null || body.isBlank()) {
                return;
            }
            JsonNode root = objectMapper.readTree(body);
            JsonNode data = root.path("data");
            if (data.isArray()) {
                for (JsonNode item : data) {
                    Integer uid = item.path("userId").asInt(-1);
                    if (uid > 0) {
                        projectionMapper.upsertAuthorProfile(
                                uid,
                                item.path("username").asString(null),
                                item.path("nickname").asString(null),
                                item.path("avatar").asString(null));
                    }
                }
            }
        } catch (Exception e) {
            LOGGER.debug("Could not sync author {} from hub-user: {}", userId, e.getMessage());
        }
    }
}
