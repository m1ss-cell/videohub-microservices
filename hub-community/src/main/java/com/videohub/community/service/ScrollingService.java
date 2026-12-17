package com.videohub.community.service;

import com.videohub.community.client.VideoAccessClient;
import com.videohub.community.client.VideoAccessClient.VideoAccessInfo;
import com.videohub.community.mapper.ScrollingMapper;
import com.videohub.community.pojo.Result;
import com.videohub.community.pojo.Scrolling;
import com.videohub.community.security.CommunityPrincipal;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

@Service
public class ScrollingService {
    private static final Pattern HEX_COLOR = Pattern.compile("^#[0-9A-Fa-f]{6}$");

    private final ScrollingMapper scrollingMapper;
    private final VideoAccessClient videoAccessClient;
    private final CommunityOutboxService outboxService;
    private final String scrollingApprovedTopic;

    public ScrollingService(
            ScrollingMapper scrollingMapper,
            VideoAccessClient videoAccessClient,
            CommunityOutboxService outboxService,
            @Value("${videohub.kafka.topics.scrolling-approved:videohub.community.scrolling.approved}") String scrollingApprovedTopic) {
        this.scrollingMapper = scrollingMapper;
        this.videoAccessClient = videoAccessClient;
        this.outboxService = outboxService;
        this.scrollingApprovedTopic = scrollingApprovedTopic;
    }

    @Transactional
    public Result<String> uploadScrolling(Scrolling scrolling, CommunityPrincipal actor) {
        if (scrolling == null || scrolling.getVideoId() == null) {
            return Result.error("缺少视频编号");
        }
        String content = scrolling.getContent() == null ? "" : scrolling.getContent().trim();
        if (content.isEmpty()) {
            return Result.error("弹幕内容不能为空");
        }
        if (content.length() > 255) {
            return Result.error("弹幕内容最多 255 个字符");
        }
        BigDecimal videoTime = scrolling.getVideoTime() == null ? BigDecimal.ZERO : scrolling.getVideoTime();
        if (videoTime.compareTo(BigDecimal.ZERO) < 0) {
            return Result.error("弹幕时间点不能为负数");
        }

        VideoAccessInfo access = videoAccessClient.checkAccess(scrolling.getVideoId(), actor.userId(), actor.roleId());
        if (!access.verified()) {
            return Result.error("无法核验视频状态，请稍后重试");
        }
        if (!access.exists() || access.deleted() || !access.visible()) {
            return Result.error("该视频不可发送弹幕或已下架");
        }

        String normalizedColor = "#FFFFFF";
        if (scrolling.getColor() != null && !scrolling.getColor().isBlank()) {
            String candidate = scrolling.getColor().trim();
            if (HEX_COLOR.matcher(candidate).matches()) {
                if ("#FFFFFF".equalsIgnoreCase(candidate) || actor.hasDanmakuColorPermission()) {
                    normalizedColor = candidate.toUpperCase();
                }
            }
        }

        scrolling.setContent(content);
        scrolling.setColor(normalizedColor);
        scrolling.setVideoTime(videoTime);
        scrolling.setCreateTime(LocalDateTime.now());
        // Manual moderation workflow: all submissions enter pending state (status = 1).
        scrolling.setStatus(1);
        scrollingMapper.insert(scrolling);
        return Result.success("等待审核");
    }

    @Transactional
    public boolean approveScrolling(Integer scrollingId) {
        if (scrollingId == null) {
            return false;
        }
        int updated = scrollingMapper.approveIfPending(scrollingId);
        if (updated == 1) {
            Scrolling approved = scrollingMapper.getById(scrollingId);
            if (approved != null) {
                outboxService.enqueue(
                        scrollingApprovedTopic,
                        "ScrollingApproved.v1",
                        String.valueOf(approved.getVideoId()),
                        "scrolling-approved:" + approved.getScrollingId(),
                        Map.of(
                                "scrollingId", approved.getScrollingId(),
                                "videoId", approved.getVideoId()
                        )
                );
            }
            return true;
        }
        return false;
    }

    @Transactional
    public boolean rejectScrolling(Integer scrollingId) {
        if (scrollingId == null) {
            return false;
        }
        return scrollingMapper.rejectIfPending(scrollingId) == 1;
    }

    public List<Scrolling> getApprovedScrollings(Integer videoId) {
        if (videoId == null) {
            return List.of();
        }
        return scrollingMapper.getApprovedByVideoId(videoId);
    }

    public List<Scrolling> getPendingScrollings() {
        return scrollingMapper.getPendingScrollings();
    }
}
