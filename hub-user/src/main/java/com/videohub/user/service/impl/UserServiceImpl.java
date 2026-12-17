package com.videohub.user.service.impl;

import com.videohub.user.mapper.PermissionMapper;
import com.videohub.user.mapper.UserMapper;
import com.videohub.user.pojo.InternalContracts.PublicUserSummary;
import com.videohub.user.pojo.User;
import com.videohub.user.pojo.UserProfileDto;
import com.videohub.user.security.SessionRevocationService;
import com.videohub.user.service.OssUrlSigner;
import com.videohub.user.service.PermissionService;
import com.videohub.user.service.UserService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;

@Service
public class UserServiceImpl implements UserService {
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final String UPPER = "ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final String LOWER = "abcdefghijkmnopqrstuvwxyz";
    private static final String DIGITS = "23456789";
    private static final String SYMBOLS = "@#$%&*!?";
    private static final String ALL_CHARS = UPPER + LOWER + DIGITS + SYMBOLS;
    private static final int MAX_BATCH_USER_IDS = 200;

    private final UserMapper userMapper;
    private final PermissionMapper permissionMapper;
    private final PermissionService permissionService;
    private final PasswordEncoder passwordEncoder;
    private final SessionRevocationService sessionRevocationService;
    private final OssUrlSigner ossUrlSigner;

    public UserServiceImpl(
            UserMapper userMapper,
            PermissionMapper permissionMapper,
            PermissionService permissionService,
            PasswordEncoder passwordEncoder,
            SessionRevocationService sessionRevocationService,
            OssUrlSigner ossUrlSigner) {
        this.userMapper = userMapper;
        this.permissionMapper = permissionMapper;
        this.permissionService = permissionService;
        this.passwordEncoder = passwordEncoder;
        this.sessionRevocationService = sessionRevocationService;
        this.ossUrlSigner = ossUrlSigner;
    }

    @Override
    public User findByUserName(String username) {
        if (username == null || username.isBlank()) {
            return null;
        }
        return userMapper.findByUserName(username.strip());
    }

    @Override
    public UserProfileDto findProfileByUserName(String username) {
        User u = findByUserName(username);
        if (u == null) {
            return null;
        }
        u.setAvatar(ossUrlSigner.signIfOwned(u.getAvatar()));
        u.setPermissionList(permissionMapper.getPermissionByUserId(u.getUserId()));
        return UserProfileDto.fromUser(u);
    }

    @Override
    public boolean register(String username, String password) {
        String encoded = passwordEncoder.encode(password);
        return userMapper.add(username, encoded) == 1;
    }

    @Override
    public boolean verifyPassword(User user, String rawPassword) {
        if (user == null || user.getPassword() == null || rawPassword == null) {
            return false;
        }
        return passwordEncoder.matches(rawPassword, user.getPassword());
    }

    @Override
    public void update(User user) {
        if (user == null || user.getUsername() == null || user.getUsername().isBlank()) {
            throw new IllegalArgumentException("用户信息不能为空");
        }
        if (user.getNickname() != null) {
            String nickname = user.getNickname().strip();
            if (nickname.codePointCount(0, nickname.length()) > 20) {
                throw new IllegalArgumentException("昵称长度不能超过 20 个字符");
            }
            user.setNickname(nickname);
        }
        userMapper.update(user);
    }

    @Override
    public void updateAvatar(String avatarUrl, String username) {
        String validated = validateAvatarAsset(avatarUrl);
        userMapper.updateAvatar(validated, username);
    }

    @Override
    public String changePassword(String username, String oldPassword, String newPassword) {
        if (username == null || username.isBlank()) {
            return "用户名不能为空";
        }
        if (oldPassword == null || oldPassword.isEmpty()) {
            return "请输入当前密码";
        }
        int newLen = newPassword == null ? 0 : newPassword.codePointCount(0, newPassword.length());
        if (newLen < 6 || newLen > 20 || newPassword.isBlank()) {
            return "新密码须为 6–20 个字符";
        }
        User existing = userMapper.findByUserName(username);
        if (existing == null) {
            return "用户不存在";
        }
        if (!passwordEncoder.matches(oldPassword, existing.getPassword())) {
            return "当前密码不正确";
        }
        if (passwordEncoder.matches(newPassword, existing.getPassword())) {
            return "新密码不能与当前密码相同";
        }
        String encoded = passwordEncoder.encode(newPassword);
        userMapper.updatePasswordByUsername(username, encoded, false);
        return null;
    }

    @Override
    public String adminResetPwd(String username, String customPassword) {
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("用户名不能为空");
        }
        User existing = userMapper.findByUserName(username.strip());
        if (existing == null) {
            throw new IllegalArgumentException("用户不存在");
        }
        String tempPassword;
        if (customPassword != null && !customPassword.isBlank()) {
            int len = customPassword.codePointCount(0, customPassword.length());
            if (len < 6 || len > 20) {
                throw new IllegalArgumentException("密码须为 6–20 个字符");
            }
            tempPassword = customPassword;
        } else {
            tempPassword = generateTemporaryPassword(12);
        }
        String encoded = passwordEncoder.encode(tempPassword);
        userMapper.updatePasswordByUsername(existing.getUsername(), encoded, true);
        // Require the user to log in again after an admin password reset.
        sessionRevocationService.revokeSessionsForUser(existing.getUsername());
        return tempPassword;
    }

    private String generateTemporaryPassword(int length) {
        List<Character> chars = new ArrayList<>(length);
        chars.add(UPPER.charAt(SECURE_RANDOM.nextInt(UPPER.length())));
        chars.add(LOWER.charAt(SECURE_RANDOM.nextInt(LOWER.length())));
        chars.add(DIGITS.charAt(SECURE_RANDOM.nextInt(DIGITS.length())));
        chars.add(SYMBOLS.charAt(SECURE_RANDOM.nextInt(SYMBOLS.length())));
        for (int i = chars.size(); i < length; i++) {
            chars.add(ALL_CHARS.charAt(SECURE_RANDOM.nextInt(ALL_CHARS.length())));
        }
        Collections.shuffle(chars, SECURE_RANDOM);
        StringBuilder sb = new StringBuilder(length);
        for (char c : chars) {
            sb.append(c);
        }
        return sb.toString();
    }

    private String validateAvatarAsset(String avatarUrl) {
        if (avatarUrl == null || avatarUrl.isBlank()) {
            throw new IllegalArgumentException("头像地址不能为空");
        }
        String trimmed = avatarUrl.strip();
        if (trimmed.length() > 1024) {
            throw new IllegalArgumentException("头像地址过长");
        }
        for (int i = 0; i < trimmed.length(); i++) {
            char c = trimmed.charAt(i);
            if (Character.isISOControl(c)) {
                throw new IllegalArgumentException("头像地址包含非法字符");
            }
        }
        String lower = trimmed.toLowerCase(Locale.ROOT);
        boolean allowed = lower.startsWith("/media/")
                || lower.startsWith("https://")
                || lower.startsWith("http://");
        if (!allowed || trimmed.contains("..")) {
            throw new IllegalArgumentException("头像地址须为已验证的媒体资产路径或合法 URL");
        }
        return trimmed;
    }

    @Override
    public UserProfileDto getByUserId(Integer id) {
        if (id == null) {
            return null;
        }
        User u = userMapper.getByUserId(id);
        if (u == null) {
            return null;
        }
        u.setAvatar(ossUrlSigner.signIfOwned(u.getAvatar()));
        u.setPermissionList(permissionMapper.getPermissionByUserId(id));
        return UserProfileDto.fromUser(u);
    }

    @Override
    public void frozenUser(Integer userId) {
        if (userId == null) {
            throw new IllegalArgumentException("用户编号不能为空");
        }
        userMapper.frozenUser(userId);
        User frozen = userMapper.getByUserId(userId);
        if (frozen != null) {
            sessionRevocationService.revokeSessionsForUser(frozen.getUsername());
        }
    }

    @Override
    public void thawUser(Integer userId) {
        if (userId == null) {
            throw new IllegalArgumentException("用户编号不能为空");
        }
        userMapper.thawUser(userId);
    }

    @Override
    public List<UserProfileDto> getAllUser() {
        List<User> list = userMapper.getAllUser();
        List<UserProfileDto> result = new ArrayList<>(list.size());
        for (User u : list) {
            u.setAvatar(ossUrlSigner.signIfOwned(u.getAvatar()));
            u.setPermissionList(permissionMapper.getPermissionByUserId(u.getUserId()));
            result.add(UserProfileDto.fromUser(u));
        }
        return result;
    }

    @Override
    public void addPermissions(Integer userId, Integer permission) {
        permissionService.setPermission(userId, permission);
    }

    @Override
    public void deletePermissions(Integer userId, Integer permission) {
        if (userId == null || permission == null) {
            throw new IllegalArgumentException("用户编号和权限编号不能为空");
        }
        userMapper.deletePermissions(userId, permission);
    }

    @Override
    public List<PublicUserSummary> findPublicSummariesByUserIds(List<Integer> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return List.of();
        }
        LinkedHashSet<Integer> uniqueIds = new LinkedHashSet<>();
        for (Integer id : userIds) {
            if (id != null && id > 0) {
                uniqueIds.add(id);
                if (uniqueIds.size() >= MAX_BATCH_USER_IDS) {
                    break;
                }
            }
        }
        if (uniqueIds.isEmpty()) {
            return List.of();
        }
        List<User> users = userMapper.findByUserIds(new ArrayList<>(uniqueIds));
        List<PublicUserSummary> summaries = new ArrayList<>(users.size());
        for (User u : users) {
            summaries.add(PublicUserSummary.fromUser(u));
        }
        return summaries;
    }
}
