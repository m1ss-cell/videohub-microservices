package com.videohub.video.pojo;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public final class VideoContracts {
    private VideoContracts() {
    }

    public record UploadInitRequest(
            String purpose,
            String filename,
            String contentType,
            Long size
    ) {
    }

    public record UploadInitResponse(
            String uploadId,
            String purpose,
            String objectKey,
            String uploadUrl,
            String method,
            Map<String, String> headers,
            Instant expiresAt
    ) {
    }

    public record UploadCompleteRequest(
            Long actualSize,
            String checksum
    ) {
    }

    public record UploadCompleteResponse(
            String assetId,
            String uploadId,
            String purpose,
            String objectKey,
            String mediaPath
    ) {
    }

    public record PlaybackAuthResponse(
            Integer videoId,
            boolean playable,
            String hlsStatus,
            Integer sourceVersion,
            Integer activeHlsVersion,
            List<String> allowedQualities,
            String masterUrl,
            Map<String, String> streams,
            Instant expiresAt
    ) {
    }

    public record VideoAccessResponse(
            boolean exists,
            boolean deleted,
            Integer videoId,
            Integer uploaderId,
            Integer status,
            boolean visible,
            boolean canManage
    ) {
    }

    public static class MediaUploadAsset {
        private String uploadId;
        private String assetId;
        private Integer uploaderId;
        private String purpose;
        private String objectKey;
        private String contentType;
        private Long expectedSize;
        private Long actualSize;
        private String checksum;
        private String status;
        private LocalDateTime expiresAt;
        private LocalDateTime createdAt;
        private LocalDateTime completedAt;

        public String getUploadId() {
            return uploadId;
        }

        public void setUploadId(String uploadId) {
            this.uploadId = uploadId;
        }

        public String getAssetId() {
            return assetId;
        }

        public void setAssetId(String assetId) {
            this.assetId = assetId;
        }

        public Integer getUploaderId() {
            return uploaderId;
        }

        public void setUploaderId(Integer uploaderId) {
            this.uploaderId = uploaderId;
        }

        public String getPurpose() {
            return purpose;
        }

        public void setPurpose(String purpose) {
            this.purpose = purpose;
        }

        public String getObjectKey() {
            return objectKey;
        }

        public void setObjectKey(String objectKey) {
            this.objectKey = objectKey;
        }

        public String getContentType() {
            return contentType;
        }

        public void setContentType(String contentType) {
            this.contentType = contentType;
        }

        public Long getExpectedSize() {
            return expectedSize;
        }

        public void setExpectedSize(Long expectedSize) {
            this.expectedSize = expectedSize;
        }

        public Long getActualSize() {
            return actualSize;
        }

        public void setActualSize(Long actualSize) {
            this.actualSize = actualSize;
        }

        public String getChecksum() {
            return checksum;
        }

        public void setChecksum(String checksum) {
            this.checksum = checksum;
        }

        public String getStatus() {
            return status;
        }

        public void setStatus(String status) {
            this.status = status;
        }

        public LocalDateTime getExpiresAt() {
            return expiresAt;
        }

        public void setExpiresAt(LocalDateTime expiresAt) {
            this.expiresAt = expiresAt;
        }

        public LocalDateTime getCreatedAt() {
            return createdAt;
        }

        public void setCreatedAt(LocalDateTime createdAt) {
            this.createdAt = createdAt;
        }

        public LocalDateTime getCompletedAt() {
            return completedAt;
        }

        public void setCompletedAt(LocalDateTime completedAt) {
            this.completedAt = completedAt;
        }
    }

    public static class OutboxEvent {
        private String eventId;
        private String topic;
        private String eventType;
        private String aggregateId;
        private String dedupKey;
        private String payload;
        private String status;
        private Integer retryCount;
        private String lastError;
        private LocalDateTime createdAt;
        private LocalDateTime sentAt;

        public String getEventId() {
            return eventId;
        }

        public void setEventId(String eventId) {
            this.eventId = eventId;
        }

        public String getTopic() {
            return topic;
        }

        public void setTopic(String topic) {
            this.topic = topic;
        }

        public String getEventType() {
            return eventType;
        }

        public void setEventType(String eventType) {
            this.eventType = eventType;
        }

        public String getAggregateId() {
            return aggregateId;
        }

        public void setAggregateId(String aggregateId) {
            this.aggregateId = aggregateId;
        }

        public String getDedupKey() {
            return dedupKey;
        }

        public void setDedupKey(String dedupKey) {
            this.dedupKey = dedupKey;
        }

        public String getPayload() {
            return payload;
        }

        public void setPayload(String payload) {
            this.payload = payload;
        }

        public String getStatus() {
            return status;
        }

        public void setStatus(String status) {
            this.status = status;
        }

        public Integer getRetryCount() {
            return retryCount;
        }

        public void setRetryCount(Integer retryCount) {
            this.retryCount = retryCount;
        }

        public String getLastError() {
            return lastError;
        }

        public void setLastError(String lastError) {
            this.lastError = lastError;
        }

        public LocalDateTime getCreatedAt() {
            return createdAt;
        }

        public void setCreatedAt(LocalDateTime createdAt) {
            this.createdAt = createdAt;
        }

        public LocalDateTime getSentAt() {
            return sentAt;
        }

        public void setSentAt(LocalDateTime sentAt) {
            this.sentAt = sentAt;
        }
    }
}
