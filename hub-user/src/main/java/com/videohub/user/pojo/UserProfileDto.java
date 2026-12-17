package com.videohub.user.pojo;

import java.util.Collections;
import java.util.List;

/**
 * Safe user profile and login response DTO that never exposes password hashes.
 */
public class UserProfileDto {
    private Integer userId;
    private String username;
    private String avatar;
    private String nickname;
    private Integer status;
    private Integer roleId;
    private Boolean mustResetPassword;
    private List<Integer> permissionList;
    private List<Integer> followerIdList;
    private List<Integer> followingIdList;

    public static UserProfileDto fromUser(User user) {
        if (user == null) {
            return null;
        }
        UserProfileDto dto = new UserProfileDto();
        dto.setUserId(user.getUserId());
        dto.setUsername(user.getUsername());
        dto.setAvatar(user.getAvatar());
        dto.setNickname(user.getNickname());
        dto.setStatus(user.getStatus());
        dto.setRoleId(user.getRoleId());
        dto.setMustResetPassword(Boolean.TRUE.equals(user.getMustResetPassword()));
        dto.setPermissionList(user.getPermissionList() == null ? Collections.emptyList() : user.getPermissionList());
        dto.setFollowerIdList(Collections.emptyList());
        dto.setFollowingIdList(Collections.emptyList());
        return dto;
    }

    public Integer getUserId() {
        return userId;
    }

    public void setUserId(Integer userId) {
        this.userId = userId;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getAvatar() {
        return avatar;
    }

    public void setAvatar(String avatar) {
        this.avatar = avatar;
    }

    public String getNickname() {
        return nickname;
    }

    public void setNickname(String nickname) {
        this.nickname = nickname;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }

    public Integer getRoleId() {
        return roleId;
    }

    public void setRoleId(Integer roleId) {
        this.roleId = roleId;
    }

    public Boolean getMustResetPassword() {
        return mustResetPassword;
    }

    public void setMustResetPassword(Boolean mustResetPassword) {
        this.mustResetPassword = mustResetPassword;
    }

    public List<Integer> getPermissionList() {
        return permissionList;
    }

    public void setPermissionList(List<Integer> permissionList) {
        this.permissionList = permissionList;
    }

    public List<Integer> getFollowerIdList() {
        return followerIdList;
    }

    public void setFollowerIdList(List<Integer> followerIdList) {
        this.followerIdList = followerIdList;
    }

    public List<Integer> getFollowingIdList() {
        return followingIdList;
    }

    public void setFollowingIdList(List<Integer> followingIdList) {
        this.followingIdList = followingIdList;
    }
}
