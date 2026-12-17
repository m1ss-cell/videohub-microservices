package com.videohub.business.security;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.Collection;
import java.util.Set;
import java.util.stream.Collectors;

public record BusinessPrincipal(
        Integer userId,
        String username,
        Integer roleId,
        Set<String> roles
) {
    public static final int ROLE_ADVERTISER = 3;
    public static final int ROLE_ADMIN = 4;

    public boolean isAdmin() {
        return Integer.valueOf(ROLE_ADMIN).equals(roleId) || roles.contains("ROLE_ADMIN");
    }

    public boolean isAdvertiserOrAdmin() {
        return isAdmin() || Integer.valueOf(ROLE_ADVERTISER).equals(roleId) || roles.contains("ROLE_ADVERTISER");
    }

    public Collection<GrantedAuthority> toAuthorities() {
        return roles.stream().map(SimpleGrantedAuthority::new).collect(Collectors.toList());
    }

    public static BusinessPrincipal fromJwt(Jwt jwt) {
        Integer uid = toInt(jwt.getClaim("uid"));
        if (uid == null && jwt.getSubject() != null) {
            try {
                uid = Integer.parseInt(jwt.getSubject());
            } catch (NumberFormatException ignored) {
                uid = null;
            }
        }
        String username = jwt.getClaimAsString("username");
        Integer roleId = toInt(jwt.getClaim("roleId"));
        Set<String> roles = jwt.getClaim("roles") instanceof Collection<?> col
                ? col.stream().filter(v -> v != null).map(Object::toString).collect(Collectors.toUnmodifiableSet())
                : Set.of();
        return new BusinessPrincipal(uid, username, roleId, roles);
    }

    public static BusinessPrincipal currentOrNull() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) return null;
        if (auth.getPrincipal() instanceof BusinessPrincipal p) return p;
        if (auth instanceof JwtAuthenticationToken jt) return fromJwt(jt.getToken());
        return null;
    }

    public static BusinessPrincipal requireCurrent() {
        BusinessPrincipal p = currentOrNull();
        if (p == null || p.userId() == null) {
            throw new AccessDeniedException("未登录或访问令牌已失效，请重新登录");
        }
        return p;
    }

    private static Integer toInt(Object val) {
        if (val instanceof Number n) return n.intValue();
        if (val instanceof String s && !s.isBlank()) {
            try {
                return Integer.parseInt(s.strip());
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }
}
