package com.videohub.community.controller;

import com.videohub.community.pojo.Result;
import com.videohub.community.pojo.Scrolling;
import com.videohub.community.security.CommunityAuthContext;
import com.videohub.community.security.CommunityPrincipal;
import com.videohub.community.service.ScrollingService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/scrolling")
public class ScrollingController {

    private final ScrollingService scrollingService;

    public ScrollingController(ScrollingService scrollingService) {
        this.scrollingService = scrollingService;
    }

    @PostMapping("/upload")
    public Result<String> upload(@RequestBody Scrolling scrolling) {
        CommunityPrincipal current = CommunityAuthContext.requireCurrentUser();
        return scrollingService.uploadScrolling(scrolling, current);
    }

    @GetMapping("/get")
    public Result<List<Scrolling>> getScrolling(@RequestParam Integer videoId) {
        return Result.success(scrollingService.getApprovedScrollings(videoId));
    }

    @GetMapping("/getReviewed")
    public Result<List<Scrolling>> getReviewed() {
        // Legacy endpoint name: returns pending danmaku (status = 1) awaiting admin moderation.
        return Result.success(scrollingService.getPendingScrollings());
    }

    @PostMapping("/review")
    public Result<Void> review(@RequestParam Integer scrollingId) {
        scrollingService.approveScrolling(scrollingId);
        return Result.success();
    }

    @PostMapping("/reject")
    public Result<Void> reject(@RequestParam Integer scrollingId) {
        scrollingService.rejectScrolling(scrollingId);
        return Result.success();
    }
}
