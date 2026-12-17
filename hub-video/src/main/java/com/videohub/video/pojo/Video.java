package com.videohub.video.pojo;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.LocalDateTime;

public class Video {
    private Integer videoId;
    private String title;
    private String description;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime uploadTime;
    private String filePath;
    private Integer uploaderId;
    private String coverImg;
    private String category;
    private String tags;
    /** 0 = published (on-shelf), 1 = unlisted (off-shelf) */
    private Integer status;
    /** NONE | PROCESSING | READY | FAILED */
    private String hlsStatus;
    private String hls480pPath;
    private String hls1080pPath;
    private String hlsMasterPath;
    private Integer sourceVersion;
    private Integer activeHlsVersion;
    private String sourceAssetId;
    private Boolean deleted;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime deletedAt;

    public Integer getVideoId() {
        return videoId;
    }

    public void setVideoId(Integer videoId) {
        this.videoId = videoId;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public LocalDateTime getUploadTime() {
        return uploadTime;
    }

    public void setUploadTime(LocalDateTime uploadTime) {
        this.uploadTime = uploadTime;
    }

    public String getFilePath() {
        return filePath;
    }

    public void setFilePath(String filePath) {
        this.filePath = filePath;
    }

    public Integer getUploaderId() {
        return uploaderId;
    }

    public void setUploaderId(Integer uploaderId) {
        this.uploaderId = uploaderId;
    }

    public String getCoverImg() {
        return coverImg;
    }

    public void setCoverImg(String coverImg) {
        this.coverImg = coverImg;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public String getTags() {
        return tags;
    }

    public void setTags(String tags) {
        this.tags = tags;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }

    public String getHlsStatus() {
        return hlsStatus;
    }

    public void setHlsStatus(String hlsStatus) {
        this.hlsStatus = hlsStatus;
    }

    public String getHls480pPath() {
        return hls480pPath;
    }

    public void setHls480pPath(String hls480pPath) {
        this.hls480pPath = hls480pPath;
    }

    public String getHls1080pPath() {
        return hls1080pPath;
    }

    public void setHls1080pPath(String hls1080pPath) {
        this.hls1080pPath = hls1080pPath;
    }

    public String getHlsMasterPath() {
        return hlsMasterPath;
    }

    public void setHlsMasterPath(String hlsMasterPath) {
        this.hlsMasterPath = hlsMasterPath;
    }

    public Integer getSourceVersion() {
        return sourceVersion;
    }

    public void setSourceVersion(Integer sourceVersion) {
        this.sourceVersion = sourceVersion;
    }

    public Integer getActiveHlsVersion() {
        return activeHlsVersion;
    }

    public void setActiveHlsVersion(Integer activeHlsVersion) {
        this.activeHlsVersion = activeHlsVersion;
    }

    public String getSourceAssetId() {
        return sourceAssetId;
    }

    public void setSourceAssetId(String sourceAssetId) {
        this.sourceAssetId = sourceAssetId;
    }

    public Boolean getDeleted() {
        return deleted;
    }

    public void setDeleted(Boolean deleted) {
        this.deleted = deleted;
    }

    public LocalDateTime getDeletedAt() {
        return deletedAt;
    }

    public void setDeletedAt(LocalDateTime deletedAt) {
        this.deletedAt = deletedAt;
    }
}
