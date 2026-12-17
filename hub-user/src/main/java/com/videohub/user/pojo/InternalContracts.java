package com.videohub.user.pojo;

import java.time.Instant;
import java.util.List;

public final class InternalContracts {
    private InternalContracts() {
    }

    public record TokenExchangeRequest(String audience, String sessionId) {
    }

    public record TokenExchangeResponse(
            String token,
            Instant expiresAt,
            String audience,
            Integer userId,
            String username,
            Integer roleId,
            List<String> roles,
            List<Integer> permissions
    ) {
    }

    public record BatchUserQueryRequest(List<Integer> userIds) {
    }

    public record PublicUserSummary(
            Integer userId,
            String username,
            String nickname,
            String avatar,
            Integer roleId,
            Integer status
    ) {
        public static PublicUserSummary fromUser(User user) {
            return new PublicUserSummary(
                    user.getUserId(),
                    user.getUsername(),
                    user.getNickname(),
                    user.getAvatar(),
                    user.getRoleId(),
                    user.getStatus()
            );
        }
    }
}
