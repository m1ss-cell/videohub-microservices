package com.videohub.video.controller;

import com.videohub.video.pojo.Result;
import com.videohub.video.pojo.VideoContracts.VideoAccessResponse;
import com.videohub.video.service.VideoService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Internal endpoint for peer microservices (hub-community, hub-analytics) to verify video ownership & visibility.
 */
@RestController
@RequestMapping("/internal/videos")
public class InternalVideoController {

    private final VideoService videoService;

    public InternalVideoController(VideoService videoService) {
        this.videoService = videoService;
    }

    @GetMapping("/{id}/access")
    public Result<VideoAccessResponse> checkAccess(
            @PathVariable("id") Integer videoId,
            @RequestParam(required = false) Integer userId,
            @RequestParam(required = false) Integer roleId) {
        return Result.success(videoService.checkVideoAccess(videoId, userId, roleId));
    }
}
