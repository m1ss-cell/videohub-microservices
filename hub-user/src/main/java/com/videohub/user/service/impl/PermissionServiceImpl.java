package com.videohub.user.service.impl;

import com.videohub.user.mapper.PermissionMapper;
import com.videohub.user.mapper.UserMapper;
import com.videohub.user.service.PermissionService;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class PermissionServiceImpl implements PermissionService {

    private final PermissionMapper permissionMapper;
    private final UserMapper userMapper;

    public PermissionServiceImpl(PermissionMapper permissionMapper, UserMapper userMapper) {
        this.permissionMapper = permissionMapper;
        this.userMapper = userMapper;
    }

    @Override
    public void setPermission(Integer userId, Integer permissionId) {
        if (userId == null || permissionId == null) {
            throw new IllegalArgumentException("用户编号和权限编号不能为空");
        }
        if (userMapper.getByUserId(userId) == null) {
            throw new IllegalArgumentException("用户不存在");
        }
        if (!permissionMapper.existsPermission(permissionId)) {
            throw new IllegalArgumentException("权限编号无效");
        }
        permissionMapper.setPermission(userId, permissionId);
    }

    @Override
    public List<Integer> getPermissionByUserId(Integer userId) {
        if (userId == null) {
            return List.of();
        }
        return permissionMapper.getPermissionByUserId(userId);
    }
}
