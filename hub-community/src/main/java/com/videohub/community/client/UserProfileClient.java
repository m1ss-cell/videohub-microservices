package com.videohub.community.client;

import com.videohub.community.config.SecurityConfig;
import com.videohub.community.mapper.CommunitySupportMapper;
import com.videohub.community.pojo.CommunityContracts.UserSummary;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Hydrates public user summaries from local cache and lazily refreshes misses via hub-user POST /internal/users/batch.
 */
@Component
public class UserProfileClient {
    private static final Logger LOGGER = LoggerFactory.getLogger(UserProfileClient.class);

    private final CommunitySupportMapper supportMapper;
    private final RestClient restClient;
    private final ObjectMapper objectMapper;

    public UserProfileClient(
            CommunitySupportMapper supportMapper,
            ObjectMapper objectMapper,
            @Value("${videohub.internal.user-service-url:http://127.0.0.1:8081}") String userServiceUrl,
            @Value("${videohub.internal.shared-secret}") String internalSecret) {
        this.supportMapper = supportMapper;
        this.objectMapper = objectMapper;
        this.restClient = RestClient.builder()
                .baseUrl(userServiceUrl)
                .defaultHeader(SecurityConfig.INTERNAL_TOKEN_HEADER, internalSecret)
                .build();
    }

    public Map<Integer, UserSummary> getUserSummaries(Collection<Integer> userIds) {
        Map<Integer, UserSummary> result = new LinkedHashMap<>();
        if (userIds == null || userIds.isEmpty()) {
            return result;
        }
        Set<Integer> uniqueIds = new LinkedHashSet<>();
        for (Integer id : userIds) {
            if (id != null && id > 0) {
                uniqueIds.add(id);
            }
        }
        if (uniqueIds.isEmpty()) {
            return result;
        }

        List<UserSummary> cached = supportMapper.findCachedUsers(new ArrayList<>(uniqueIds));
        for (UserSummary u : cached) {
            result.put(u.getUserId(), u);
        }

        List<Integer> missing = uniqueIds.stream().filter(id -> !result.containsKey(id)).toList();
        if (!missing.isEmpty()) {
            fetchAndCache(missing, result);
        }
        return result;
    }

    public UserSummary getUserSummaryOrFallback(Integer userId) {
        if (userId == null) {
            return fallback(null);
        }
        UserSummary found = getUserSummaries(List.of(userId)).get(userId);
        return found != null ? found : fallback(userId);
    }

    private void fetchAndCache(List<Integer> missingIds, Map<Integer, UserSummary> target) {
        try {
            String body = restClient.post()
                    .uri("/internal/users/batch")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("userIds", missingIds))
                    .retrieve()
                    .body(String.class);
            if (body == null || body.isBlank()) {
                return;
            }
            JsonNode data = objectMapper.readTree(body).path("data");
            if (data.isArray()) {
                for (JsonNode item : data) {
                    int uid = item.path("userId").asInt(-1);
                    if (uid <= 0) continue;
                    UserSummary summary = new UserSummary();
                    summary.setUserId(uid);
                    summary.setUsername(item.path("username").asString(null));
                    summary.setNickname(item.path("nickname").asString(null));
                    summary.setAvatar(item.path("avatar").asString(null));
                    summary.setRoleId(item.path("roleId").isInt() ? item.path("roleId").asInt() : 1);
                    summary.setStatus(item.path("status").isInt() ? item.path("status").asInt() : 0);
                    supportMapper.upsertUserCache(summary);
                    target.put(uid, summary);
                }
            }
        } catch (Exception e) {
            LOGGER.debug("Could not batch-fetch users {} from hub-user: {}", missingIds, e.getMessage());
        }
    }

    private static UserSummary fallback(Integer userId) {
        UserSummary u = new UserSummary();
        u.setUserId(userId);
        u.setNickname("未知用户");
        return u;
    }
}
