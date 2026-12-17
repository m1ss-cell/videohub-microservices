package com.videohub.user.security;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

public final class AuthContext {
    private AuthContext() {
    }

    public static AuthUserDetails currentUserOrNull() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            return null;
        }
        Object principal = auth.getPrincipal();
        if (principal instanceof AuthUserDetails details) {
            return details;
        }
        return null;
    }

    public static AuthUserDetails requireCurrentUser() {
        AuthUserDetails details = currentUserOrNull();
        if (details == null) {
            throw new AccessDeniedException("未登录或会话已过期，请重新登录");
        }
        return details;
    }
}
