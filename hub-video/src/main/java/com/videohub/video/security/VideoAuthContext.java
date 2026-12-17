package com.videohub.video.security;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

public final class VideoAuthContext {
    private VideoAuthContext() {
    }

    public static VideoPrincipal currentUserOrNull() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            return null;
        }
        if (auth.getPrincipal() instanceof VideoPrincipal principal) {
            return principal;
        }
        if (auth instanceof JwtAuthenticationToken jwtAuth) {
            return VideoPrincipal.fromJwt(jwtAuth.getToken());
        }
        if (auth.getPrincipal() instanceof Jwt jwt) {
            return VideoPrincipal.fromJwt(jwt);
        }
        return null;
    }

    public static VideoPrincipal requireCurrentUser() {
        VideoPrincipal principal = currentUserOrNull();
        if (principal == null || principal.userId() == null) {
            throw new AccessDeniedException("未登录或会话已过期，请重新登录");
        }
        return principal;
    }
}
