package com.videohub.community.security;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

public final class CommunityAuthContext {
    private CommunityAuthContext() {
    }

    public static CommunityPrincipal currentUserOrNull() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            return null;
        }
        if (auth.getPrincipal() instanceof CommunityPrincipal principal) {
            return principal;
        }
        if (auth instanceof JwtAuthenticationToken jwtAuth) {
            return CommunityPrincipal.fromJwt(jwtAuth.getToken());
        }
        if (auth.getPrincipal() instanceof Jwt jwt) {
            return CommunityPrincipal.fromJwt(jwt);
        }
        return null;
    }

    public static CommunityPrincipal requireCurrentUser() {
        CommunityPrincipal principal = currentUserOrNull();
        if (principal == null || principal.userId() == null) {
            throw new AccessDeniedException("未登录或访问令牌已失效，请重新登录");
        }
        return principal;
    }

    public static void requireSelfOnly(Integer targetUserId) {
        CommunityPrincipal current = requireCurrentUser();
        if (targetUserId != null && !targetUserId.equals(current.userId())) {
            throw new AccessDeniedException("仅允许访问或操作本人的私信资源");
        }
    }
}
