package com.videohub.user.service;

import com.videohub.user.pojo.InternalContracts.PublicUserSummary;
import com.videohub.user.pojo.User;
import com.videohub.user.pojo.UserProfileDto;

import java.util.List;

public interface UserService {
    User findByUserName(String username);

    UserProfileDto findProfileByUserName(String username);

    boolean register(String username, String password);

    boolean verifyPassword(User user, String rawPassword);

    void update(User user);

    void updateAvatar(String avatarUrl, String username);

    String changePassword(String username, String oldPassword, String newPassword);

    String adminResetPwd(String username, String customPassword);

    UserProfileDto getByUserId(Integer id);

    void frozenUser(Integer userId);

    void thawUser(Integer userId);

    List<UserProfileDto> getAllUser();

    void addPermissions(Integer userId, Integer permission);

    void deletePermissions(Integer userId, Integer permission);

    List<PublicUserSummary> findPublicSummariesByUserIds(List<Integer> userIds);
}
