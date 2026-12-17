package com.videohub.user.controller;

import com.videohub.user.pojo.Result;
import com.videohub.user.service.PermissionService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/permission")
public class PermissionController {

    private final PermissionService permissionService;

    public PermissionController(PermissionService permissionService) {
        this.permissionService = permissionService;
    }

    @PostMapping("/setPermission")
    public Result<Void> setPermission(
            @RequestParam Integer userId,
            @RequestParam Integer permissionId) {
        permissionService.setPermission(userId, permissionId);
        return Result.success();
    }
}
