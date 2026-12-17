package com.videohub.video.security;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public record VideoPrincipal(
        Integer userId,
        String username,
        Integer roleId,
        Set<String> roles,
        Set<Integer> permissions
) {
    public static final int ROLE_ADMIN = 4;
    public static final int HD_PERMISSION_ID = 1;

    public boolean isAdmin() {
        return Integer.valueOf(ROLE_ADMIN).equals(roleId) || roles.contains("ROLE_ADMIN");
    }

    public boolean hasHdPermission() {
        return isAdmin() || permissions.contains(HD_PERMISSION_ID);
    }

    public boolean canManageVideo(Integer uploaderId) {
        return isAdmin() || (userId != null && userId.equals(uploaderId));
    }

    public Collection<GrantedAuthority> toAuthorities() {
        List<GrantedAuthority> authorities = new ArrayList<>();
        for (String role : roles) {
            authorities.add(new SimpleGrantedAuthority(role));
        }
        return authorities;
    }

    public static VideoPrincipal fromJwt(Jwt jwt) {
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
        Set<String> roles = extractStringSet(jwt.getClaim("roles"));
        Set<Integer> permissions = extractIntSet(jwt.getClaim("permissions"));
        return new VideoPrincipal(uid, username, roleId, roles, permissions);
    }

    private static Integer toInt(Object val) {
        if (val instanceof Number n) {
            return n.intValue();
        }
        if (val instanceof String s && !s.isBlank()) {
            try {
                return Integer.parseInt(s.strip());
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    private static Set<String> extractStringSet(Object claim) {
        if (claim instanceof Collection<?> col) {
            return col.stream()
                    .filter(item -> item != null && !item.toString().isBlank())
                    .map(Object::toString)
                    .collect(Collectors.toUnmodifiableSet());
        }
        return Set.of();
    }

    private static Set<Integer> extractIntSet(Object claim) {
        if (claim instanceof Collection<?> col) {
            return col.stream()
                    .map(VideoPrincipal::toInt)
                    .filter(v -> v != null)
                    .collect(Collectors.toUnmodifiableSet());
        }
        return Set.of();
    }
}
