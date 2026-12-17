package com.videohub.video.controller;

import com.videohub.video.pojo.Result;
import com.videohub.video.pojo.Video;
import com.videohub.video.pojo.VideoCardDto;
import com.videohub.video.pojo.VideoContracts.PlaybackAuthResponse;
import com.videohub.video.security.VideoAuthContext;
import com.videohub.video.security.VideoPrincipal;
import com.videohub.video.service.VideoService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/video")
public class VideoController {

    private final VideoService videoService;

    public VideoController(VideoService videoService) {
        this.videoService = videoService;
    }

    @PostMapping("/uploadVideo")
    public Result<Video> uploadVideo(@RequestBody Video video) {
        VideoPrincipal current = VideoAuthContext.requireCurrentUser();
        return Result.success(videoService.uploadVideo(video, current.userId()));
    }

    @PutMapping("/update")
    public Result<Video> updateVideo(@RequestBody Video video) {
        VideoPrincipal current = VideoAuthContext.requireCurrentUser();
        return videoService.updateVideo(video, current.userId(), current.isAdmin());
    }

    @PatchMapping("/{id}/status")
    public Result<Video> updateVideoStatus(
            @PathVariable("id") Integer id,
            @RequestParam Integer status) {
        VideoPrincipal current = VideoAuthContext.requireCurrentUser();
        return videoService.updateVideoStatus(id, status, current.userId(), current.isAdmin());
    }

    @DeleteMapping("/{id}")
    public Result<Void> deleteVideo(@PathVariable("id") Integer id) {
        VideoPrincipal current = VideoAuthContext.requireCurrentUser();
        return videoService.deleteVideo(id, current.userId(), current.isAdmin());
    }

    @PostMapping("/{id}/hls/prepare")
    public Result<Video> prepareHls(@PathVariable("id") Integer id) {
        VideoPrincipal current = VideoAuthContext.requireCurrentUser();
        return videoService.prepareHls(id, current.userId(), current.isAdmin());
    }

    @GetMapping("/getByUserId")
    public Result<List<Video>> getByUserId(@RequestParam Integer userId) {
        VideoPrincipal current = VideoAuthContext.currentUserOrNull();
        boolean includeOffShelf = current != null && current.canManageVideo(userId);
        return Result.success(videoService.getByUserId(userId, includeOffShelf));
    }

    @GetMapping("/getVideo")
    public Result<List<Video>> getVideo(
            @RequestParam(required = false) List<Integer> excludeIds,
            @RequestParam(defaultValue = "12") Integer count) {
        return Result.success(videoService.getVideo(excludeIds, count));
    }

    @GetMapping("/getVideoById")
    public Result<Video> getVideoById(@RequestParam Integer videoId) {
        Video video = videoService.getVideoById(videoId);
        if (video == null) {
            return Result.error("视频不存在");
        }
        VideoPrincipal current = VideoAuthContext.currentUserOrNull();
        if (video.getStatus() != null && video.getStatus() == 1) {
            boolean allowed = current != null && current.canManageVideo(video.getUploaderId());
            if (!allowed) {
                return Result.error("该视频已下架");
            }
        }
        // Per architecture spec: reading details must never schedule transcode jobs.
        return Result.success(video);
    }

    @GetMapping("/feed")
    public Result<Map<String, Object>> getFeed(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String category,
            @RequestParam(defaultValue = "latest") String sort,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "12") int pageSize) {
        return Result.success(videoService.getFeed(keyword, category, sort, page, pageSize));
    }

    @GetMapping("/recommend")
    public Result<Map<String, Object>> getRecommend(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) List<Integer> excludeIds,
            @RequestParam(defaultValue = "12") int limit) {
        return Result.success(videoService.getRecommendedFeed(category, excludeIds, limit));
    }

    @GetMapping("/related")
    public Result<List<VideoCardDto>> getRelated(
            @RequestParam Integer videoId,
            @RequestParam(defaultValue = "6") int limit) {
        return Result.success(videoService.getRelatedVideos(videoId, limit));
    }

    @GetMapping("/followingFeed")
    public Result<Map<String, Object>> getFollowingFeed(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "12") int pageSize) {
        VideoPrincipal current = VideoAuthContext.requireCurrentUser();
        return Result.success(videoService.getFollowingFeed(current.userId(), page, pageSize));
    }

    @GetMapping("/favorites")
    public Result<Map<String, Object>> getFavorites(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "12") int pageSize) {
        VideoPrincipal current = VideoAuthContext.requireCurrentUser();
        return Result.success(videoService.getFavoriteVideos(current.userId(), page, pageSize));
    }

    @GetMapping("/{id}/playback")
    public Result<PlaybackAuthResponse> playback(@PathVariable("id") Integer id) {
        VideoPrincipal current = VideoAuthContext.currentUserOrNull();
        return Result.success(videoService.getPlaybackAuthorization(id, current));
    }
}
