package com.videohub.community.controller;

import com.videohub.community.pojo.Result;
import com.videohub.community.security.CommunityAuthContext;
import com.videohub.community.security.CommunityPrincipal;
import com.videohub.community.service.FollowService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/follow")
public class FollowController {

    private final FollowService followService;

    public FollowController(FollowService followService) {
        this.followService = followService;
    }

    @GetMapping("/getFollower")
    public Result<List<Integer>> getFollower(@RequestParam Integer userId) {
        return Result.success(followService.getFollower(userId));
    }

    @GetMapping("/getFollowing")
    public Result<List<Integer>> getFollowing(@RequestParam Integer userId) {
        return Result.success(followService.getFollowing(userId));
    }

    @PostMapping("/setFollow")
    public Result<Void> setFollow(
            @RequestParam(required = false) Integer followerId,
            @RequestParam Integer followingId,
            @RequestParam(required = false) Integer videoId) {
        CommunityPrincipal current = CommunityAuthContext.requireCurrentUser();
        if (followingId == null || followingId.equals(current.userId())) {
            return Result.error("不能关注自己");
        }
        followService.setFollow(current.userId(), followingId, videoId);
        return Result.success();
    }

    @PostMapping("/unFollow")
    public Result<Void> unFollow(
            @RequestParam(required = false) Integer followerId,
            @RequestParam Integer followingId) {
        CommunityPrincipal current = CommunityAuthContext.requireCurrentUser();
        if (followingId == null) {
            return Result.error("缺少目标用户");
        }
        followService.unFollow(current.userId(), followingId);
        return Result.success();
    }
}
