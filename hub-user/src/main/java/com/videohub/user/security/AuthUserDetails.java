package com.videohub.user.security;

import com.videohub.user.pojo.User;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.io.Serial;
import java.io.Serializable;
import java.util.Collection;
import java.util.List;

/**
 * Authenticated session principal persisted in Redis (never stores passwords).
 */
public class AuthUserDetails implements UserDetails, Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    public static final int ROLE_USER = 1;
    public static final int ROLE_ADVERTISER = 3;
    public static final int ROLE_ADMIN = 4;

    private final Integer userId;
    private final String username;
    private final Integer roleId;
    private final Integer status;

    public AuthUserDetails(Integer userId, String username, Integer roleId, Integer status) {
        this.userId = userId;
        this.username = username;
        this.roleId = roleId;
        this.status = status;
    }

    public static AuthUserDetails fromUser(User user) {
        return new AuthUserDetails(
                user.getUserId(),
                user.getUsername(),
                user.getRoleId(),
                user.getStatus()
        );
    }

    public Integer getUserId() {
        return userId;
    }

    public Integer getRoleId() {
        return roleId;
    }

    public Integer getStatus() {
        return status;
    }

    public boolean isAdmin() {
        return Integer.valueOf(ROLE_ADMIN).equals(roleId);
    }

    public boolean isAdvertiser() {
        return Integer.valueOf(ROLE_ADVERTISER).equals(roleId);
    }

    public boolean isFrozen() {
        return status != null && status == 1;
    }

    public List<String> getRoleNames() {
        if (isAdmin()) {
            return List.of("ROLE_ADMIN", "ROLE_ADVERTISER", "ROLE_USER");
        }
        if (isAdvertiser()) {
            return List.of("ROLE_ADVERTISER", "ROLE_USER");
        }
        return List.of("ROLE_USER");
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return getRoleNames().stream()
                .map(SimpleGrantedAuthority::new)
                .toList();
    }

    @Override
    public String getPassword() {
        return null;
    }

    @Override
    public String getUsername() {
        return username;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return !isFrozen();
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return !isFrozen();
    }
}
