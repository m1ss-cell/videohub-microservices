package com.videohub.business.pojo;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public final class BusinessModels {
    private BusinessModels() {
    }

    public static class AdSlot {
        private Integer adSlotId;
        private BigDecimal monthlyPrice;
        private Integer status;
        private Integer usable;

        public Integer getAdSlotId() { return adSlotId; }
        public void setAdSlotId(Integer adSlotId) { this.adSlotId = adSlotId; }
        public BigDecimal getMonthlyPrice() { return monthlyPrice; }
        public void setMonthlyPrice(BigDecimal monthlyPrice) { this.monthlyPrice = monthlyPrice; }
        public Integer getStatus() { return status; }
        public void setStatus(Integer status) { this.status = status; }
        public Integer getUsable() { return usable; }
        public void setUsable(Integer usable) { this.usable = usable; }
    }

    public static class AdSlotOrder {
        private Integer adSlotOrderId;
        private Integer masterId;
        private Integer leaseTerm;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime createTime;
        private BigDecimal total;
        /** 0 = unused, 1 = used */
        private Integer status;
        /** UNPAID | PAID | CANCELLED */
        private String paymentStatus;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime paidTime;

        public Integer getAdSlotOrderId() { return adSlotOrderId; }
        public void setAdSlotOrderId(Integer adSlotOrderId) { this.adSlotOrderId = adSlotOrderId; }
        public Integer getMasterId() { return masterId; }
        public void setMasterId(Integer masterId) { this.masterId = masterId; }
        public Integer getLeaseTerm() { return leaseTerm; }
        public void setLeaseTerm(Integer leaseTerm) { this.leaseTerm = leaseTerm; }
        public LocalDateTime getCreateTime() { return createTime; }
        public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
        public BigDecimal getTotal() { return total; }
        public void setTotal(BigDecimal total) { this.total = total; }
        public Integer getStatus() { return status; }
        public void setStatus(Integer status) { this.status = status; }
        public String getPaymentStatus() { return paymentStatus; }
        public void setPaymentStatus(String paymentStatus) { this.paymentStatus = paymentStatus; }
        public LocalDateTime getPaidTime() { return paidTime; }
        public void setPaidTime(LocalDateTime paidTime) { this.paidTime = paidTime; }
    }

    public static class Advertisement {
        private Integer advertisementId;
        private String title;
        private String filePath;
        private Integer uploaderId;
        private String coverImg;
        private Integer viewCount;
        private Integer clickCount;
        private Integer impressionCount;
        private Integer uniqueVisitors;
        private Integer completionCount;
        private String status;
        private Integer adSlotOrderId;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime startTime;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime endTime;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime createTime;
        private Double ctr;

        public Integer getAdvertisementId() { return advertisementId; }
        public void setAdvertisementId(Integer advertisementId) { this.advertisementId = advertisementId; }
        public String getTitle() { return title; }
        public void setTitle(String title) { this.title = title; }
        public String getFilePath() { return filePath; }
        public void setFilePath(String filePath) { this.filePath = filePath; }
        public Integer getUploaderId() { return uploaderId; }
        public void setUploaderId(Integer uploaderId) { this.uploaderId = uploaderId; }
        public String getCoverImg() { return coverImg; }
        public void setCoverImg(String coverImg) { this.coverImg = coverImg; }
        public Integer getViewCount() { return viewCount; }
        public void setViewCount(Integer viewCount) { this.viewCount = viewCount; }
        public Integer getClickCount() { return clickCount; }
        public void setClickCount(Integer clickCount) { this.clickCount = clickCount; }
        public Integer getImpressionCount() { return impressionCount; }
        public void setImpressionCount(Integer impressionCount) { this.impressionCount = impressionCount; }
        public Integer getUniqueVisitors() { return uniqueVisitors; }
        public void setUniqueVisitors(Integer uniqueVisitors) { this.uniqueVisitors = uniqueVisitors; }
        public Integer getCompletionCount() { return completionCount; }
        public void setCompletionCount(Integer completionCount) { this.completionCount = completionCount; }
        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }
        public Integer getAdSlotOrderId() { return adSlotOrderId; }
        public void setAdSlotOrderId(Integer adSlotOrderId) { this.adSlotOrderId = adSlotOrderId; }
        public LocalDateTime getStartTime() { return startTime; }
        public void setStartTime(LocalDateTime startTime) { this.startTime = startTime; }
        public LocalDateTime getEndTime() { return endTime; }
        public void setEndTime(LocalDateTime endTime) { this.endTime = endTime; }
        public LocalDateTime getCreateTime() { return createTime; }
        public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
        public Double getCtr() { return ctr; }
        public void setCtr(Double ctr) { this.ctr = ctr; }
    }

    public static class AdDailyStat {
        @JsonFormat(pattern = "yyyy-MM-dd")
        private LocalDate statDate;
        private Integer impressions = 0;
        private Integer uniqueVisitors = 0;
        private Integer clicks = 0;
        private Integer completions = 0;

        public LocalDate getStatDate() { return statDate; }
        public void setStatDate(LocalDate statDate) { this.statDate = statDate; }
        public Integer getImpressions() { return impressions; }
        public void setImpressions(Integer impressions) { this.impressions = impressions; }
        public Integer getUniqueVisitors() { return uniqueVisitors; }
        public void setUniqueVisitors(Integer uniqueVisitors) { this.uniqueVisitors = uniqueVisitors; }
        public Integer getClicks() { return clicks; }
        public void setClicks(Integer clicks) { this.clicks = clicks; }
        public Integer getCompletions() { return completions; }
        public void setCompletions(Integer completions) { this.completions = completions; }
    }

    public static class CooperationRequest {
        private Integer requestId;
        private Integer initiatorId;
        private Integer targetUserId;
        private String cooperationType;
        private String contactMethod;
        private String contactInfo;
        private BigDecimal budget;
        private String subject;
        private String detail;
        private String status;
        private String replyNote;
        private Integer version;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime createTime;
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime updateTime;

        public Integer getRequestId() { return requestId; }
        public void setRequestId(Integer requestId) { this.requestId = requestId; }
        public Integer getInitiatorId() { return initiatorId; }
        public void setInitiatorId(Integer initiatorId) { this.initiatorId = initiatorId; }
        public Integer getTargetUserId() { return targetUserId; }
        public void setTargetUserId(Integer targetUserId) { this.targetUserId = targetUserId; }
        public String getCooperationType() { return cooperationType; }
        public void setCooperationType(String cooperationType) { this.cooperationType = cooperationType; }
        public String getContactMethod() { return contactMethod; }
        public void setContactMethod(String contactMethod) { this.contactMethod = contactMethod; }
        public String getContactInfo() { return contactInfo; }
        public void setContactInfo(String contactInfo) { this.contactInfo = contactInfo; }
        public BigDecimal getBudget() { return budget; }
        public void setBudget(BigDecimal budget) { this.budget = budget; }
        public String getSubject() { return subject; }
        public void setSubject(String subject) { this.subject = subject; }
        public String getDetail() { return detail; }
        public void setDetail(String detail) { this.detail = detail; }
        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }
        public String getReplyNote() { return replyNote; }
        public void setReplyNote(String replyNote) { this.replyNote = replyNote; }
        public Integer getVersion() { return version; }
        public void setVersion(Integer version) { this.version = version; }
        public LocalDateTime getCreateTime() { return createTime; }
        public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
        public LocalDateTime getUpdateTime() { return updateTime; }
        public void setUpdateTime(LocalDateTime updateTime) { this.updateTime = updateTime; }
    }

    public static class CreatorPartnerDto {
        private Integer userId;
        private String username;
        private String nickname;
        private String avatar;
        private Integer videoCount;

        public Integer getUserId() { return userId; }
        public void setUserId(Integer userId) { this.userId = userId; }
        public String getUsername() { return username; }
        public void setUsername(String username) { this.username = username; }
        public String getNickname() { return nickname; }
        public void setNickname(String nickname) { this.nickname = nickname; }
        public String getAvatar() { return avatar; }
        public void setAvatar(String avatar) { this.avatar = avatar; }
        public Integer getVideoCount() { return videoCount; }
        public void setVideoCount(Integer videoCount) { this.videoCount = videoCount; }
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

        public String getEventId() { return eventId; }
        public void setEventId(String eventId) { this.eventId = eventId; }
        public String getTopic() { return topic; }
        public void setTopic(String topic) { this.topic = topic; }
        public String getEventType() { return eventType; }
        public void setEventType(String eventType) { this.eventType = eventType; }
        public String getAggregateId() { return aggregateId; }
        public void setAggregateId(String aggregateId) { this.aggregateId = aggregateId; }
        public String getDedupKey() { return dedupKey; }
        public void setDedupKey(String dedupKey) { this.dedupKey = dedupKey; }
        public String getPayload() { return payload; }
        public void setPayload(String payload) { this.payload = payload; }
        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }
        public Integer getRetryCount() { return retryCount; }
        public void setRetryCount(Integer retryCount) { this.retryCount = retryCount; }
        public String getLastError() { return lastError; }
        public void setLastError(String lastError) { this.lastError = lastError; }
        public LocalDateTime getCreatedAt() { return createdAt; }
        public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
        public LocalDateTime getSentAt() { return sentAt; }
        public void setSentAt(LocalDateTime sentAt) { this.sentAt = sentAt; }
    }
}
