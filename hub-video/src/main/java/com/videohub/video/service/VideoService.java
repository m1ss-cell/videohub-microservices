package com.videohub.video.service;

import com.videohub.video.pojo.Result;
import com.videohub.video.pojo.Video;
import com.videohub.video.pojo.VideoCardDto;
import com.videohub.video.pojo.VideoContracts.PlaybackAuthResponse;
import com.videohub.video.pojo.VideoContracts.VideoAccessResponse;
import com.videohub.video.security.VideoPrincipal;

import java.util.List;
import java.util.Map;

public interface VideoService {
    Video uploadVideo(Video video, Integer uploaderId);

    Result<Video> updateVideo(Video patch, Integer actorUserId, boolean isAdmin);

    Result<Video> updateVideoStatus(Integer videoId, Integer status, Integer actorUserId, boolean isAdmin);

    Result<Void> deleteVideo(Integer videoId, Integer actorUserId, boolean isAdmin);

    Result<Video> prepareHls(Integer videoId, Integer actorUserId, boolean isAdmin);

    List<Video> getByUserId(Integer userId, boolean includeOffShelf);

    List<Video> getVideo(List<Integer> excludeIds, Integer count);

    Video getVideoById(Integer videoId);

    Map<String, Object> getFeed(String keyword, String category, String sort, int page, int pageSize);

    List<VideoCardDto> getRelatedVideos(Integer videoId, int limit);

    Map<String, Object> getFollowingFeed(Integer userId, int page, int pageSize);

    Map<String, Object> getFavoriteVideos(Integer userId, int page, int pageSize);

    Map<String, Object> getRecommendedFeed(String category, List<Integer> excludeIds, int limit);

    PlaybackAuthResponse getPlaybackAuthorization(Integer videoId, VideoPrincipal viewer);

    VideoAccessResponse checkVideoAccess(Integer videoId, Integer userId, Integer roleId);
}
