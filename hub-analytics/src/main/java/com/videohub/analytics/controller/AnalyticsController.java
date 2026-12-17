package com.videohub.analytics.controller;

import com.videohub.analytics.pojo.AnalyticsModels.ViewTrackRequest;
import com.videohub.analytics.pojo.AnalyticsModels.WatchProgressRequest;
import com.videohub.analytics.pojo.Result;
import com.videohub.analytics.security.AnalyticsPrincipal;
import com.videohub.analytics.service.AnalyticsService;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    public AnalyticsController(AnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping("/analytics/creator/overview")
    public Result<Map<String, Object>> getCreatorOverview(
            @RequestParam(required = false) Integer userId,
            @RequestParam(defaultValue = "30d") String range) {
        AnalyticsPrincipal current = AnalyticsPrincipal.requireCurrent();
        if (userId != null && !userId.equals(current.userId()) && !current.isAdmin()) {
            throw new AccessDeniedException("无权限查看其他创作者的数据概况");
        }
        Integer targetUserId = userId != null ? userId : current.userId();
        return Result.success(analyticsService.getCreatorOverview(targetUserId, range));
    }

    @GetMapping("/analytics/video/detail")
    public Result<Map<String, Object>> getVideoDetail(
            @RequestParam Integer videoId,
            @RequestParam(defaultValue = "30d") String range) {
        AnalyticsPrincipal current = AnalyticsPrincipal.requireCurrent();
        return Result.success(analyticsService.getVideoDetail(videoId, range, current));
    }

    @PostMapping("/analytics/video/view")
    public Result<Map<String, Object>> recordViewEvent(@RequestBody ViewTrackRequest request) {
        AnalyticsPrincipal current = AnalyticsPrincipal.currentOrNull();
        return Result.success(analyticsService.recordViewEvent(request, current == null ? null : current.userId()));
    }

    @PostMapping("/analytics/video/watch-progress")
    public Result<Void> recordWatchProgress(@RequestBody WatchProgressRequest request) {
        analyticsService.recordWatchProgress(request);
        return Result.success();
    }

    @PostMapping("/video/increaseViewCount")
    public Result<Void> increaseViewCount(@RequestParam Integer videoId) {
        AnalyticsPrincipal current = AnalyticsPrincipal.currentOrNull();
        ViewTrackRequest req = new ViewTrackRequest();
        req.setVideoId(videoId);
        req.setSource("首页推荐");
        analyticsService.recordViewEvent(req, current == null ? null : current.userId());
        return Result.success();
    }

    @GetMapping("/video/getCountByVideoId")
    public Result<List<Integer>> getCountByVideoId(@RequestParam Integer videoId) {
        AnalyticsPrincipal current = AnalyticsPrincipal.requireCurrent();
        return Result.success(analyticsService.getLastSixMonthsViews(videoId, current));
    }
}
