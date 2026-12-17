package com.videohub.analytics.service;

import com.videohub.analytics.client.VideoOwnershipClient;
import com.videohub.analytics.client.VideoOwnershipClient.VideoAccess;
import com.videohub.analytics.mapper.AnalyticsMapper;
import com.videohub.analytics.pojo.AnalyticsModels.CurrentVideoStats;
import com.videohub.analytics.pojo.AnalyticsModels.DailyStatPoint;
import com.videohub.analytics.pojo.AnalyticsModels.RetentionBucketStat;
import com.videohub.analytics.pojo.AnalyticsModels.TrafficSourceStat;
import com.videohub.analytics.pojo.AnalyticsModels.ViewTrackRequest;
import com.videohub.analytics.pojo.AnalyticsModels.WatchProgressRequest;
import com.videohub.analytics.security.AnalyticsPrincipal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
public class AnalyticsService {
    private static final Logger LOGGER = LoggerFactory.getLogger(AnalyticsService.class);
    private static final LocalDate ALL_TIME_START = LocalDate.of(2023, 1, 1);

    private final AnalyticsMapper analyticsMapper;
    private final VideoOwnershipClient ownershipClient;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final String viewSummaryTopic;

    public AnalyticsService(
            AnalyticsMapper analyticsMapper,
            VideoOwnershipClient ownershipClient,
            KafkaTemplate<String, String> kafkaTemplate,
            ObjectMapper objectMapper,
            @Value("${videohub.kafka.topics.view-summary-updated:videohub.analytics.view-summary}") String viewSummaryTopic) {
        this.analyticsMapper = analyticsMapper;
        this.ownershipClient = ownershipClient;
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
        this.viewSummaryTopic = viewSummaryTopic;
    }

    @Transactional
    public Map<String, Object> recordViewEvent(ViewTrackRequest req, Integer authenticatedUserId) {
        if (req == null || req.getVideoId() == null) {
            throw new IllegalArgumentException("缺少 videoId");
        }
        String eventType = (req.getEventType() == null || req.getEventType().isBlank())
                ? "PLAY_START" : req.getEventType().trim().toUpperCase(Locale.ROOT);
        if (req.getPlaySessionId() != null && !req.getPlaySessionId().isBlank()) {
            int claimed = analyticsMapper.tryClaimPlaySessionEvent(
                    req.getPlaySessionId().strip(), eventType, req.getVideoId());
            if (claimed == 0) {
                return Map.of("videoId", req.getVideoId(), "deduplicated", true);
            }
        }
        if (req.getEventId() != null && !req.getEventId().isBlank()) {
            int claimed = analyticsMapper.tryClaimEvent("http-ingest", req.getEventId().strip(), "video.view");
            if (claimed == 0) {
                return Map.of("videoId", req.getVideoId(), "deduplicated", true);
            }
        }

        LocalDate today = LocalDate.now();
        String visitorKey = authenticatedUserId != null
                ? "u:" + authenticatedUserId
                : ((req.getVisitorKey() == null || req.getVisitorKey().isBlank())
                        ? "anon:" + UUID.randomUUID() : "g:" + req.getVisitorKey().trim());
        String source = (req.getSource() == null || req.getSource().isBlank()) ? "首页推荐" : req.getSource().trim();

        int uniqueInc = analyticsMapper.insertDailyViewer(req.getVideoId(), today, visitorKey) > 0 ? 1 : 0;
        analyticsMapper.incrementDailyView(req.getVideoId(), today, uniqueInc);
        analyticsMapper.incrementMonthlyView(req.getVideoId(), today.withDayOfMonth(1));
        analyticsMapper.incrementTrafficSource(req.getVideoId(), source);
        analyticsMapper.adjustCurrentStats(req.getVideoId(), 1, 0, 0, 0, 0);

        publishViewSummaryAsync(req.getVideoId());
        return Map.of("videoId", req.getVideoId(), "deduplicated", false, "uniqueViewer", uniqueInc == 1);
    }

    @Transactional
    public void recordWatchProgress(WatchProgressRequest req) {
        if (req == null || req.getVideoId() == null) {
            return;
        }
        if (req.getEventId() != null && !req.getEventId().isBlank()) {
            if (analyticsMapper.tryClaimEvent("http-ingest", req.getEventId().strip(), "video.watch-progress") == 0) {
                return;
            }
        }
        int watchSec = req.getWatchSeconds() == null ? 0 : Math.max(0, Math.min(req.getWatchSeconds(), 7200));
        double pct = req.getProgressPct() == null ? 0.0 : Math.max(0.0, Math.min(req.getProgressPct(), 100.0));
        boolean reachedCompletion = Boolean.TRUE.equals(req.getCompleted()) || pct >= 95.0;

        int completionInc = 0;
        if (reachedCompletion) {
            if (req.getPlaySessionId() != null && !req.getPlaySessionId().isBlank()) {
                completionInc = analyticsMapper.tryClaimPlaySessionEvent(
                        req.getPlaySessionId().strip(), "COMPLETE", req.getVideoId()) > 0 ? 1 : 0;
            } else {
                completionInc = 1;
            }
        }

        analyticsMapper.recordDailyWatchProgress(req.getVideoId(), LocalDate.now(), watchSec, completionInc);
        int maxBucket = Math.min(9, (int) Math.floor(pct / 10.0));
        for (int b = 0; b <= maxBucket; b++) {
            analyticsMapper.incrementRetentionBucket(req.getVideoId(), b);
        }
    }

    public List<Integer> getLastSixMonthsViews(Integer videoId, AnalyticsPrincipal actor) {
        requireVideoManageAccess(videoId, actor);
        LocalDate currentMonth = LocalDate.now().withDayOfMonth(1);
        List<Integer> counts = new ArrayList<>(6);
        for (int i = 5; i >= 0; i--) {
            Integer c = analyticsMapper.getMonthlyViewCount(videoId, currentMonth.minusMonths(i));
            counts.add(c == null ? 0 : c);
        }
        return counts;
    }

    public Map<String, Object> getCreatorOverview(Integer targetUserId, String range) {
        boolean all = "all".equalsIgnoreCase(range == null ? "" : range.trim());
        LocalDate end = LocalDate.now();
        LocalDate start = all ? ALL_TIME_START : end.minusDays(parseRangeDays(range) - 1L);

        List<DailyStatPoint> rawTrend = analyticsMapper.getCreatorDailyTrend(targetUserId, start, end);
        List<DailyStatPoint> trend = all ? rawTrend : fillMissingDates(rawTrend, start, end);
        List<TrafficSourceStat> sources = analyticsMapper.getCreatorTrafficSources(targetUserId);
        populatePercentages(sources);

        long totalViews = 0, uniqueViewers = 0, likes = 0, favs = 0, shares = 0, comments = 0, danmaku = 0, completions = 0, watchSec = 0, newFollowers = 0;
        for (DailyStatPoint p : trend) {
            totalViews += nz(p.getViewCount());
            uniqueViewers += nz(p.getUniqueViewers());
            likes += nz(p.getLikeCount());
            favs += nz(p.getFavoriteCount());
            shares += nz(p.getShareCount());
            comments += nz(p.getCommentCount());
            danmaku += nz(p.getDanmakuCount());
            completions += nz(p.getCompletionCount());
            watchSec += nz(p.getWatchDurationSec());
            newFollowers += nz(p.getNewFollowers());
        }

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("videoCount", analyticsMapper.countCreatorVideos(targetUserId));
        summary.put("totalViews", totalViews);
        summary.put("uniqueViewers", uniqueViewers);
        summary.put("totalLikes", likes);
        summary.put("totalFavorites", favs);
        summary.put("totalShares", shares);
        summary.put("totalComments", comments);
        summary.put("totalDanmaku", danmaku);
        summary.put("newFollowers", newFollowers);
        summary.put("completionRate", totalViews > 0 ? round1(Math.min(100.0, completions * 100.0 / totalViews)) : 0.0);
        summary.put("avgWatchDurationSec", totalViews > 0 ? round1((double) watchSec / totalViews) : 0.0);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("range", range == null ? "30d" : range);
        res.put("startDate", all ? "全部历史" : start.toString());
        res.put("endDate", end.toString());
        res.put("summary", summary);
        res.put("dailyTrend", trend);
        res.put("trafficSources", sources);
        return res;
    }

    public Map<String, Object> getVideoDetail(Integer videoId, String range, AnalyticsPrincipal actor) {
        requireVideoManageAccess(videoId, actor);
        boolean all = "all".equalsIgnoreCase(range == null ? "" : range.trim());
        LocalDate end = LocalDate.now();
        LocalDate start = all ? ALL_TIME_START : end.minusDays(parseRangeDays(range) - 1L);

        List<DailyStatPoint> rawTrend = analyticsMapper.getVideoDailyTrend(videoId, start, end);
        List<DailyStatPoint> trend = all ? rawTrend : fillMissingDates(rawTrend, start, end);
        List<TrafficSourceStat> sources = analyticsMapper.getVideoTrafficSources(videoId);
        populatePercentages(sources);
        List<RetentionBucketStat> retention = analyticsMapper.getRetentionBuckets(videoId);
        CurrentVideoStats current = analyticsMapper.getCurrentStats(videoId);

        long totalViews = 0, uniqueViewers = 0, likes = 0, favs = 0, shares = 0, comments = 0, danmaku = 0, completions = 0, watchSec = 0;
        for (DailyStatPoint p : trend) {
            totalViews += nz(p.getViewCount());
            uniqueViewers += nz(p.getUniqueViewers());
            likes += nz(p.getLikeCount());
            favs += nz(p.getFavoriteCount());
            shares += nz(p.getShareCount());
            comments += nz(p.getCommentCount());
            danmaku += nz(p.getDanmakuCount());
            completions += nz(p.getCompletionCount());
            watchSec += nz(p.getWatchDurationSec());
        }

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("totalViews", totalViews);
        summary.put("uniqueViewers", uniqueViewers);
        summary.put("totalLikes", likes);
        summary.put("totalFavorites", favs);
        summary.put("totalShares", shares);
        summary.put("totalComments", comments);
        summary.put("totalDanmaku", danmaku);
        summary.put("currentLikes", current == null ? 0L : nz(current.getCurrentLikes()));
        summary.put("currentFavorites", current == null ? 0L : nz(current.getCurrentFavorites()));
        summary.put("currentComments", current == null ? 0L : nz(current.getCurrentComments()));
        summary.put("currentDanmaku", current == null ? 0L : nz(current.getCurrentDanmaku()));
        summary.put("completionCount", completions);
        summary.put("completionRate", totalViews > 0 ? round1(Math.min(100.0, completions * 100.0 / totalViews)) : 0.0);
        summary.put("avgWatchDurationSec", totalViews > 0 ? round1((double) watchSec / totalViews) : 0.0);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("videoId", videoId);
        res.put("range", range == null ? "30d" : range);
        res.put("summary", summary);
        res.put("dailyTrend", trend);
        res.put("trafficSources", sources);
        res.put("retentionBuckets", retention);
        return res;
    }

    private void requireVideoManageAccess(Integer videoId, AnalyticsPrincipal actor) {
        VideoAccess access = ownershipClient.verifyAccess(videoId, actor.userId(), actor.roleId());
        if (!access.verified()) {
            throw new AccessDeniedException("无法核验视频归属权限，拒绝访问报表");
        }
        if (!access.exists() || access.deleted()) {
            throw new IllegalArgumentException("视频不存在");
        }
        if (!actor.isAdmin() && !access.canManage()) {
            throw new AccessDeniedException("仅视频作者或管理员可查看该作品的播放数据");
        }
        if (access.uploaderId() != null) {
            analyticsMapper.upsertVideoMeta(videoId, access.uploaderId(), null);
        }
    }

    private void publishViewSummaryAsync(Integer videoId) {
        CurrentVideoStats stats = analyticsMapper.getCurrentStats(videoId);
        if (stats == null) return;
        Thread.startVirtualThread(() -> {
            try {
                Map<String, Object> msg = Map.of(
                        "eventId", UUID.randomUUID().toString(),
                        "eventType", "VideoStatsUpdated.v1",
                        "videoId", videoId,
                        "totalViews", nz(stats.getTotalViews()),
                        "occurredAt", Instant.now().toString()
                );
                kafkaTemplate.send(viewSummaryTopic, String.valueOf(videoId), objectMapper.writeValueAsString(msg));
            } catch (Exception e) {
                LOGGER.debug("Failed to publish VideoStatsUpdated.v1 for {}: {}", videoId, e.getMessage());
            }
        });
    }

    private static int parseRangeDays(String range) {
        if (range == null) return 30;
        return switch (range.toLowerCase(Locale.ROOT)) {
            case "7d" -> 7;
            case "90d" -> 90;
            case "180d", "6m" -> 180;
            default -> 30;
        };
    }

    private static List<DailyStatPoint> fillMissingDates(List<DailyStatPoint> raw, LocalDate start, LocalDate end) {
        Map<LocalDate, DailyStatPoint> byDate = new HashMap<>();
        for (DailyStatPoint p : raw) {
            if (p.getStatDate() != null) byDate.put(p.getStatDate(), p);
        }
        List<DailyStatPoint> out = new ArrayList<>();
        for (LocalDate d = start; !d.isAfter(end); d = d.plusDays(1)) {
            DailyStatPoint existing = byDate.get(d);
            if (existing != null) {
                out.add(existing);
            } else {
                DailyStatPoint empty = new DailyStatPoint();
                empty.setStatDate(d);
                out.add(empty);
            }
        }
        return out;
    }

    private static void populatePercentages(List<TrafficSourceStat> sources) {
        long total = sources.stream().mapToLong(s -> nz(s.getViewCount())).sum();
        for (TrafficSourceStat s : sources) {
            s.setPercentage(total > 0 ? round1(nz(s.getViewCount()) * 100.0 / total) : 0.0);
        }
    }

    private static long nz(Long v) {
        return v == null ? 0L : v;
    }

    private static double round1(double v) {
        return Math.round(v * 10.0) / 10.0;
    }
}
