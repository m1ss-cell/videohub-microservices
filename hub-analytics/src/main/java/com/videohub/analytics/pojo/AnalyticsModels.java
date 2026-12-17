package com.videohub.analytics.pojo;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.LocalDate;

public final class AnalyticsModels {
    private AnalyticsModels() {
    }

    public static class ViewTrackRequest {
        private Integer videoId;
        private String source;
        private String visitorKey;
        private String eventId;
        private String playSessionId;
        /** VISIT or PLAY_START (defaults to PLAY_START for backward compatibility) */
        private String eventType;

        public Integer getVideoId() {
            return videoId;
        }

        public void setVideoId(Integer videoId) {
            this.videoId = videoId;
        }

        public String getSource() {
            return source;
        }

        public void setSource(String source) {
            this.source = source;
        }

        public String getVisitorKey() {
            return visitorKey;
        }

        public void setVisitorKey(String visitorKey) {
            this.visitorKey = visitorKey;
        }

        public String getEventId() {
            return eventId;
        }

        public void setEventId(String eventId) {
            this.eventId = eventId;
        }

        public String getPlaySessionId() {
            return playSessionId;
        }

        public void setPlaySessionId(String playSessionId) {
            this.playSessionId = playSessionId;
        }

        public String getEventType() {
            return eventType;
        }

        public void setEventType(String eventType) {
            this.eventType = eventType;
        }
    }

    public static class WatchProgressRequest {
        private Integer videoId;
        private Integer watchSeconds;
        private Double durationSeconds;
        private Double progressPct;
        private Boolean completed;
        private String playSessionId;
        private String eventId;

        public Integer getVideoId() {
            return videoId;
        }

        public void setVideoId(Integer videoId) {
            this.videoId = videoId;
        }

        public Integer getWatchSeconds() {
            return watchSeconds;
        }

        public void setWatchSeconds(Integer watchSeconds) {
            this.watchSeconds = watchSeconds;
        }

        public Double getDurationSeconds() {
            return durationSeconds;
        }

        public void setDurationSeconds(Double durationSeconds) {
            this.durationSeconds = durationSeconds;
        }

        public Double getProgressPct() {
            return progressPct;
        }

        public void setProgressPct(Double progressPct) {
            this.progressPct = progressPct;
        }

        public Boolean getCompleted() {
            return completed;
        }

        public void setCompleted(Boolean completed) {
            this.completed = completed;
        }

        public String getPlaySessionId() {
            return playSessionId;
        }

        public void setPlaySessionId(String playSessionId) {
            this.playSessionId = playSessionId;
        }

        public String getEventId() {
            return eventId;
        }

        public void setEventId(String eventId) {
            this.eventId = eventId;
        }
    }

    public static class DailyStatPoint {
        @JsonFormat(pattern = "yyyy-MM-dd")
        private LocalDate statDate;
        private Long viewCount = 0L;
        private Long uniqueViewers = 0L;
        private Long likeCount = 0L;
        private Long favoriteCount = 0L;
        private Long shareCount = 0L;
        private Long commentCount = 0L;
        private Long danmakuCount = 0L;
        private Long completionCount = 0L;
        private Long watchDurationSec = 0L;
        private Long newFollowers = 0L;

        public LocalDate getStatDate() {
            return statDate;
        }

        public void setStatDate(LocalDate statDate) {
            this.statDate = statDate;
        }

        public Long getViewCount() {
            return viewCount;
        }

        public void setViewCount(Long viewCount) {
            this.viewCount = viewCount;
        }

        public Long getUniqueViewers() {
            return uniqueViewers;
        }

        public void setUniqueViewers(Long uniqueViewers) {
            this.uniqueViewers = uniqueViewers;
        }

        public Long getLikeCount() {
            return likeCount;
        }

        public void setLikeCount(Long likeCount) {
            this.likeCount = likeCount;
        }

        public Long getFavoriteCount() {
            return favoriteCount;
        }

        public void setFavoriteCount(Long favoriteCount) {
            this.favoriteCount = favoriteCount;
        }

        public Long getShareCount() {
            return shareCount;
        }

        public void setShareCount(Long shareCount) {
            this.shareCount = shareCount;
        }

        public Long getCommentCount() {
            return commentCount;
        }

        public void setCommentCount(Long commentCount) {
            this.commentCount = commentCount;
        }

        public Long getDanmakuCount() {
            return danmakuCount;
        }

        public void setDanmakuCount(Long danmakuCount) {
            this.danmakuCount = danmakuCount;
        }

        public Long getCompletionCount() {
            return completionCount;
        }

        public void setCompletionCount(Long completionCount) {
            this.completionCount = completionCount;
        }

        public Long getWatchDurationSec() {
            return watchDurationSec;
        }

        public void setWatchDurationSec(Long watchDurationSec) {
            this.watchDurationSec = watchDurationSec;
        }

        public Long getNewFollowers() {
            return newFollowers;
        }

        public void setNewFollowers(Long newFollowers) {
            this.newFollowers = newFollowers;
        }
    }

    public static class TrafficSourceStat {
        private String sourceName;
        private Long viewCount = 0L;
        private Double percentage = 0.0;

        public String getSourceName() {
            return sourceName;
        }

        public void setSourceName(String sourceName) {
            this.sourceName = sourceName;
        }

        public Long getViewCount() {
            return viewCount;
        }

        public void setViewCount(Long viewCount) {
            this.viewCount = viewCount;
        }

        public Double getPercentage() {
            return percentage;
        }

        public void setPercentage(Double percentage) {
            this.percentage = percentage;
        }
    }

    public static class RetentionBucketStat {
        private Integer bucketIndex;
        private Long reachCount = 0L;

        public Integer getBucketIndex() {
            return bucketIndex;
        }

        public void setBucketIndex(Integer bucketIndex) {
            this.bucketIndex = bucketIndex;
        }

        public Long getReachCount() {
            return reachCount;
        }

        public void setReachCount(Long reachCount) {
            this.reachCount = reachCount;
        }
    }

    public static class CurrentVideoStats {
        private Integer videoId;
        private Long totalViews = 0L;
        private Long currentLikes = 0L;
        private Long currentFavorites = 0L;
        private Long currentComments = 0L;
        private Long currentDanmaku = 0L;

        public Integer getVideoId() {
            return videoId;
        }

        public void setVideoId(Integer videoId) {
            this.videoId = videoId;
        }

        public Long getTotalViews() {
            return totalViews;
        }

        public void setTotalViews(Long totalViews) {
            this.totalViews = totalViews;
        }

        public Long getCurrentLikes() {
            return currentLikes;
        }

        public void setCurrentLikes(Long currentLikes) {
            this.currentLikes = currentLikes;
        }

        public Long getCurrentFavorites() {
            return currentFavorites;
        }

        public void setCurrentFavorites(Long currentFavorites) {
            this.currentFavorites = currentFavorites;
        }

        public Long getCurrentComments() {
            return currentComments;
        }

        public void setCurrentComments(Long currentComments) {
            this.currentComments = currentComments;
        }

        public Long getCurrentDanmaku() {
            return currentDanmaku;
        }

        public void setCurrentDanmaku(Long currentDanmaku) {
            this.currentDanmaku = currentDanmaku;
        }
    }
}
