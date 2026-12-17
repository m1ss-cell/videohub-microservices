package com.videohub.mediaworker.pojo;

import java.time.LocalDateTime;

public class MediaCleanupTask {
    private String cleanupId;
    private String eventId;
    private Integer videoId;
    private Integer oldVersion;
    private String objectPrefix;
    private String status;
    private LocalDateTime eligibleAfter;
    private LocalDateTime createdAt;
    private LocalDateTime processedAt;

    public String getCleanupId() {
        return cleanupId;
    }

    public void setCleanupId(String cleanupId) {
        this.cleanupId = cleanupId;
    }

    public String getEventId() {
        return eventId;
    }

    public void setEventId(String eventId) {
        this.eventId = eventId;
    }

    public Integer getVideoId() {
        return videoId;
    }

    public void setVideoId(Integer videoId) {
        this.videoId = videoId;
    }

    public Integer getOldVersion() {
        return oldVersion;
    }

    public void setOldVersion(Integer oldVersion) {
        this.oldVersion = oldVersion;
    }

    public String getObjectPrefix() {
        return objectPrefix;
    }

    public void setObjectPrefix(String objectPrefix) {
        this.objectPrefix = objectPrefix;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public LocalDateTime getEligibleAfter() {
        return eligibleAfter;
    }

    public void setEligibleAfter(LocalDateTime eligibleAfter) {
        this.eligibleAfter = eligibleAfter;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getProcessedAt() {
        return processedAt;
    }

    public void setProcessedAt(LocalDateTime processedAt) {
        this.processedAt = processedAt;
    }
}
