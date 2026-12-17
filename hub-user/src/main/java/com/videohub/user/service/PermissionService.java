package com.videohub.user.service;

import java.util.List;

public interface PermissionService {
    void setPermission(Integer userId, Integer permissionId);

    List<Integer> getPermissionByUserId(Integer userId);
}
