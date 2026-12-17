package com.videohub.community.pojo;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class Scrolling {
    private Integer scrollingId;
    private Integer videoId;
    private String content;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String color;
    /** 0 = approved, 1 = pending review, 2 = rejected */
    private Integer status;
    private BigDecimal videoTime;

    public Integer getScrollingId() {
        return scrollingId;
    }

    public void setScrollingId(Integer scrollingId) {
        this.scrollingId = scrollingId;
    }

    public Integer getVideoId() {
        return videoId;
    }

    public void setVideoId(Integer videoId) {
        this.videoId = videoId;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public LocalDateTime getCreateTime() {
        return createTime;
    }

    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
    }

    public String getColor() {
        return color;
    }

    public void setColor(String color) {
        this.color = color;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }

    public BigDecimal getVideoTime() {
        return videoTime;
    }

    public void setVideoTime(BigDecimal videoTime) {
        this.videoTime = videoTime;
    }
}
