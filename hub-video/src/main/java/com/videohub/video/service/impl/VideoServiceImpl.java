package com.videohub.video.service.impl;

import com.videohub.video.mapper.VideoMapper;
import com.videohub.video.pojo.Result;
import com.videohub.video.pojo.Video;
import com.videohub.video.pojo.VideoCardDto;
import com.videohub.video.pojo.VideoContracts.MediaUploadAsset;
import com.videohub.video.pojo.VideoContracts.PlaybackAuthResponse;
import com.videohub.video.pojo.VideoContracts.VideoAccessResponse;
import com.videohub.video.security.VideoPrincipal;
import com.videohub.video.service.AuthorProfileSyncService;
import com.videohub.video.service.MediaUploadService;
import com.videohub.video.service.OssMediaStorage;
import com.videohub.video.service.OutboxPublisherService;
import com.videohub.video.service.VideoService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Service
public class VideoServiceImpl implements VideoService {
    private static final Logger LOGGER = LoggerFactory.getLogger(VideoServiceImpl.class);
    private static final String PROFILE_VERSION = "hls-480p-1080p-v1";
    private static final String HOT_FEED_CACHE_PREFIX = "videohub:video:hot-feed:";

    private final VideoMapper videoMapper;
    private final OssMediaStorage ossMediaStorage;
    private final MediaUploadService mediaUploadService;
    private final OutboxPublisherService outboxPublisherService;
    private final AuthorProfileSyncService authorProfileSyncService;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final String transcodeRequestedTopic;
    private final String mediaCleanupTopic;
    private final String videoDeletedTopic;
    private final Duration playbackUrlTtl;
    private final Duration hotFeedCacheTtl;

    public VideoServiceImpl(
            VideoMapper videoMapper,
            OssMediaStorage ossMediaStorage,
            MediaUploadService mediaUploadService,
            OutboxPublisherService outboxPublisherService,
            AuthorProfileSyncService authorProfileSyncService,
            StringRedisTemplate redisTemplate,
            ObjectMapper objectMapper,
            @Value("${videohub.kafka.topics.transcode-requested:videohub.transcode.requested}") String transcodeRequestedTopic,
            @Value("${videohub.kafka.topics.media-cleanup-requested:videohub.media.cleanup}") String mediaCleanupTopic,
            @Value("${videohub.kafka.topics.video-deleted:videohub.video.deleted}") String videoDeletedTopic,
            @Value("${videohub.media.playback-url-ttl:15m}") Duration playbackUrlTtl,
            @Value("${videohub.media.hot-feed-cache-ttl:30s}") Duration hotFeedCacheTtl) {
        this.videoMapper = videoMapper;
        this.ossMediaStorage = ossMediaStorage;
        this.mediaUploadService = mediaUploadService;
        this.outboxPublisherService = outboxPublisherService;
        this.authorProfileSyncService = authorProfileSyncService;
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
        this.transcodeRequestedTopic = transcodeRequestedTopic;
        this.mediaCleanupTopic = mediaCleanupTopic;
        this.videoDeletedTopic = videoDeletedTopic;
        this.playbackUrlTtl = playbackUrlTtl;
        this.hotFeedCacheTtl = hotFeedCacheTtl;
    }

    @Override
    @Transactional
    public Video uploadVideo(Video video, Integer uploaderId) {
        if (video == null) {
            throw new IllegalArgumentException("投稿参数不能为空");
        }
        String title = video.getTitle() == null ? "" : video.getTitle().strip();
        if (title.isEmpty() || title.length() > 128) {
            throw new IllegalArgumentException("视频标题须为 1–128 个字符");
        }
        video.setTitle(title);
        video.setUploaderId(uploaderId);
        video.setUploadTime(LocalDateTime.now());
        video.setStatus(0);
        video.setHlsStatus("NONE");
        video.setSourceVersion(1);
        video.setActiveHlsVersion(0);
        video.setDeleted(false);

        String sourceKey;
        if (video.getSourceAssetId() != null && !video.getSourceAssetId().isBlank()) {
            MediaUploadAsset asset = mediaUploadService.requireCompletedAsset(
                    video.getSourceAssetId().strip(), uploaderId, MediaUploadService.PURPOSE_VIDEO_SOURCE);
            sourceKey = asset.getObjectKey();
            video.setFilePath(sourceKey);
        } else {
            if (video.getFilePath() == null || video.getFilePath().isBlank()) {
                throw new IllegalArgumentException("缺少视频源文件或资产编号");
            }
            sourceKey = resolveSourceKey(video.getFilePath().strip());
        }

        videoMapper.insertVideo(video);
        authorProfileSyncService.ensureAuthorCached(uploaderId);

        enqueueTranscodeRequested(video.getVideoId(), 1, sourceKey);
        evictHotFeedCache();
        return refreshUrls(videoMapper.getVideoById(video.getVideoId()));
    }

    @Override
    @Transactional
    public Result<Video> updateVideo(Video patch, Integer actorUserId, boolean isAdmin) {
        if (patch == null || patch.getVideoId() == null) {
            return Result.error("缺少作品 ID");
        }
        Video existing = videoMapper.getVideoById(patch.getVideoId());
        if (existing == null) {
            return Result.error("作品不存在或已被删除");
        }
        if (!isAdmin && !Objects.equals(actorUserId, existing.getUploaderId())) {
            throw new AccessDeniedException("仅作品作者或管理员可编辑该视频");
        }

        String nextTitle = patch.getTitle() != null ? patch.getTitle().trim() : existing.getTitle();
        if (nextTitle == null || nextTitle.isEmpty()) {
            return Result.error("视频标题不能为空");
        }
        if (nextTitle.length() > 128) {
            return Result.error("视频标题最多 128 个字符");
        }

        String nextDesc = patch.getDescription() != null
                ? patch.getDescription().trim()
                : (existing.getDescription() == null ? "" : existing.getDescription());
        if (nextDesc.length() > 255) {
            return Result.error("视频简介最多 255 个字符");
        }

        String nextCategory = patch.getCategory() != null && !patch.getCategory().isBlank()
                ? patch.getCategory().trim()
                : (existing.getCategory() == null || existing.getCategory().isBlank() ? "综合" : existing.getCategory());
        if (nextCategory.length() > 32) {
            return Result.error("分区名称最多 32 个字符");
        }

        String nextTags = patch.getTags() != null
                ? patch.getTags().trim()
                : (existing.getTags() == null ? "" : existing.getTags());
        if (nextTags.length() > 255) {
            return Result.error("标签总长度不能超过 255 个字符");
        }

        Integer nextStatus = patch.getStatus() != null
                ? patch.getStatus()
                : (existing.getStatus() == null ? 0 : existing.getStatus());
        if (nextStatus != 0 && nextStatus != 1) {
            return Result.error("无效的作品状态");
        }

        String oldCover = existing.getCoverImg();
        String nextCover = (patch.getCoverImg() != null && !patch.getCoverImg().isBlank())
                ? normalizeStoredMediaPath(patch.getCoverImg().trim(), oldCover)
                : oldCover;

        String oldFile = existing.getFilePath();
        String nextFile = oldFile;
        String nextSourceAssetId = existing.getSourceAssetId();
        boolean sourceChanged = false;

        if (patch.getSourceAssetId() != null && !patch.getSourceAssetId().isBlank()
                && !Objects.equals(patch.getSourceAssetId().strip(), existing.getSourceAssetId())) {
            MediaUploadAsset asset = mediaUploadService.requireCompletedAsset(
                    patch.getSourceAssetId().strip(), actorUserId, MediaUploadService.PURPOSE_VIDEO_SOURCE);
            nextSourceAssetId = asset.getAssetId();
            nextFile = asset.getObjectKey();
            sourceChanged = true;
        } else if (patch.getFilePath() != null && !patch.getFilePath().isBlank()) {
            String candidate = normalizeStoredMediaPath(patch.getFilePath().trim(), oldFile);
            if (!Objects.equals(candidate, oldFile)) {
                nextFile = candidate;
                nextSourceAssetId = null;
                sourceChanged = true;
            }
        }

        int currentVersion = existing.getSourceVersion() == null ? 1 : existing.getSourceVersion();
        int nextVersion = sourceChanged ? currentVersion + 1 : currentVersion;

        Video toSave = new Video();
        toSave.setVideoId(existing.getVideoId());
        toSave.setTitle(nextTitle);
        toSave.setDescription(nextDesc);
        toSave.setCoverImg(nextCover);
        toSave.setFilePath(nextFile);
        toSave.setCategory(nextCategory);
        toSave.setTags(nextTags);
        toSave.setStatus(nextStatus);
        toSave.setSourceVersion(nextVersion);
        toSave.setSourceAssetId(nextSourceAssetId);

        videoMapper.updateVideo(toSave);

        // During source replacement, keep active_hls_version playable until the new version finishes transcoding.
        if (sourceChanged) {
            enqueueTranscodeRequested(existing.getVideoId(), nextVersion, resolveSourceKey(nextFile));
            if (oldFile != null && videoMapper.countOtherVideoMediaRefs(oldFile, existing.getVideoId()) == 0) {
                enqueueMediaCleanup(existing.getVideoId(), currentVersion, resolveSourceKey(oldFile));
            }
        }
        if (oldCover != null && !Objects.equals(oldCover, nextCover)
                && videoMapper.countOtherVideoMediaRefs(oldCover, existing.getVideoId()) == 0) {
            enqueueMediaCleanup(existing.getVideoId(), currentVersion, resolveSourceKey(oldCover));
        }

        evictHotFeedCache();
        return Result.success(refreshUrls(videoMapper.getVideoById(existing.getVideoId())));
    }

    @Override
    @Transactional
    public Result<Video> updateVideoStatus(Integer videoId, Integer status, Integer actorUserId, boolean isAdmin) {
        if (videoId == null || status == null || (status != 0 && status != 1)) {
            return Result.error("无效的作品状态参数");
        }
        Video existing = videoMapper.getVideoById(videoId);
        if (existing == null) {
            return Result.error("作品不存在");
        }
        if (!isAdmin && !Objects.equals(actorUserId, existing.getUploaderId())) {
            throw new AccessDeniedException("仅作品作者或管理员可上下架该视频");
        }
        // Re-publishing (status=0) preserves existing HLS artifacts and never re-transcodes.
        videoMapper.updateVideoStatus(videoId, status);
        evictHotFeedCache();
        return Result.success(refreshUrls(videoMapper.getVideoById(videoId)));
    }

    @Override
    @Transactional
    public Result<Void> deleteVideo(Integer videoId, Integer actorUserId, boolean isAdmin) {
        if (videoId == null) {
            return Result.error("缺少作品 ID");
        }
        Video existing = videoMapper.getVideoById(videoId);
        if (existing == null) {
            return Result.error("作品不存在或已被删除");
        }
        if (!isAdmin && !Objects.equals(actorUserId, existing.getUploaderId())) {
            throw new AccessDeniedException("仅作品作者或管理员可删除该视频");
        }

        // First disable playback & mark deleted, then emit VideoDeleted.v1 & MediaCleanupRequested.v1 via outbox.
        int updated = videoMapper.softDeleteVideo(videoId);
        if (updated == 1) {
            outboxPublisherService.enqueue(
                    videoDeletedTopic,
                    "VideoDeleted.v1",
                    String.valueOf(videoId),
                    "video-deleted:" + videoId,
                    Map.of(
                            "videoId", videoId,
                            "uploaderId", existing.getUploaderId(),
                            "deletedBy", actorUserId
                    )
            );
            enqueueMediaCleanup(videoId, existing.getSourceVersion() == null ? 1 : existing.getSourceVersion(),
                    "media/hls/" + videoId + "/");
            evictHotFeedCache();
        }
        return Result.success();
    }

    @Override
    @Transactional
    public Result<Video> prepareHls(Integer videoId, Integer actorUserId, boolean isAdmin) {
        Video video = videoMapper.getVideoById(videoId);
        if (video == null) {
            return Result.error("视频不存在");
        }
        if (!isAdmin && !Objects.equals(actorUserId, video.getUploaderId())) {
            throw new AccessDeniedException("仅作品作者或管理员可触发转码补发");
        }
        int version = video.getSourceVersion() == null ? 1 : video.getSourceVersion();
        int activeVersion = video.getActiveHlsVersion() == null ? 0 : video.getActiveHlsVersion();
        if (!"READY".equalsIgnoreCase(video.getHlsStatus()) || activeVersion < version) {
            enqueueTranscodeRequested(video.getVideoId(), version, resolveSourceKey(video.getFilePath()));
        }
        return Result.success(refreshUrls(videoMapper.getVideoById(videoId)));
    }

    @Override
    public List<Video> getByUserId(Integer userId, boolean includeOffShelf) {
        List<Video> list = includeOffShelf
                ? videoMapper.getByUserIdAll(userId)
                : videoMapper.getByUserIdPublic(userId);
        list.forEach(this::refreshUrls);
        return list;
    }

    @Override
    public List<Video> getVideo(List<Integer> excludeIds, Integer count) {
        int safeLimit = (count == null || count < 1) ? 12 : Math.min(count, 48);
        List<Integer> cleanExclude = excludeIds == null ? List.of() :
                excludeIds.stream().filter(Objects::nonNull).distinct().toList();

        List<Video> result = new ArrayList<>(videoMapper.getRandomVideosExcluding(cleanExclude, safeLimit));
        if (result.size() < safeLimit && !cleanExclude.isEmpty()) {
            int remaining = safeLimit - result.size();
            result.addAll(videoMapper.getRandomVideosByIds(cleanExclude, remaining));
        }
        result.forEach(this::refreshUrls);
        return result;
    }

    @Override
    public Video getVideoById(Integer videoId) {
        return refreshUrls(videoMapper.getVideoById(videoId));
    }

    @Override
    public Map<String, Object> getFeed(String keyword, String category, String sort, int page, int pageSize) {
        int safePage = Math.max(1, page);
        int safeSize = Math.max(1, Math.min(pageSize, 48));
        String cleanKeyword = keyword == null ? "" : keyword.trim();
        String cleanCategory = category == null ? "" : category.trim();
        String cleanSort = normalizeSort(sort);

        boolean cacheable = cleanKeyword.isEmpty() && !"random".equals(cleanSort) && safePage <= 2;
        String cacheKey = HOT_FEED_CACHE_PREFIX + cleanCategory + ":" + cleanSort + ":" + safePage + ":" + safeSize;
        if (cacheable) {
            Map<String, Object> cached = readHotFeedCache(cacheKey);
            if (cached != null) {
                return cached;
            }
        }

        int offset = (safePage - 1) * safeSize;
        List<VideoCardDto> items = videoMapper.searchFeedVideos(cleanKeyword, cleanCategory, cleanSort, safeSize, offset);
        items.forEach(this::refreshCardUrls);
        long total = videoMapper.countFeedVideos(cleanKeyword, cleanCategory);
        List<String> categories = videoMapper.listDistinctCategories();

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("items", items);
        res.put("total", total);
        res.put("page", safePage);
        res.put("pageSize", safeSize);
        res.put("hasMore", (long) safePage * safeSize < total);
        res.put("categories", categories);

        if (cacheable) {
            writeHotFeedCache(cacheKey, res);
        }
        return res;
    }

    @Override
    public List<VideoCardDto> getRelatedVideos(Integer videoId, int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 24));
        if (videoId == null) {
            List<VideoCardDto> fallback = videoMapper.searchFeedVideos("", "", "latest", safeLimit, 0);
            fallback.forEach(this::refreshCardUrls);
            return fallback;
        }
        Video current = videoMapper.getVideoById(videoId);
        List<VideoCardDto> candidates = videoMapper.findRelatedCandidates(videoId);
        if (current == null || candidates.isEmpty()) {
            List<VideoCardDto> limited = candidates.stream().limit(safeLimit).toList();
            limited.forEach(this::refreshCardUrls);
            return limited;
        }

        String curCat = current.getCategory() == null ? "" : current.getCategory().trim();
        Set<String> curTags = parseTags(current.getTags());
        Integer curUploader = current.getUploaderId();

        candidates.sort((a, b) -> {
            int scoreA = computeRelatedScore(a, curCat, curTags, curUploader);
            int scoreB = computeRelatedScore(b, curCat, curTags, curUploader);
            if (scoreA != scoreB) {
                return Integer.compare(scoreB, scoreA);
            }
            long viewsA = a.getViewCount() == null ? 0L : a.getViewCount();
            long viewsB = b.getViewCount() == null ? 0L : b.getViewCount();
            if (viewsA != viewsB) {
                return Long.compare(viewsB, viewsA);
            }
            return Integer.compare(b.getVideoId(), a.getVideoId());
        });

        List<VideoCardDto> result = candidates.stream().limit(safeLimit).toList();
        result.forEach(this::refreshCardUrls);
        return result;
    }

    @Override
    public Map<String, Object> getFollowingFeed(Integer userId, int page, int pageSize) {
        int safePage = Math.max(1, page);
        int safeSize = Math.max(1, Math.min(pageSize, 48));
        int offset = (safePage - 1) * safeSize;

        List<VideoCardDto> items = videoMapper.getFollowingFeed(userId, safeSize, offset);
        items.forEach(this::refreshCardUrls);
        long total = videoMapper.countFollowingFeed(userId);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("items", items);
        res.put("total", total);
        res.put("page", safePage);
        res.put("pageSize", safeSize);
        res.put("hasMore", (long) safePage * safeSize < total);
        return res;
    }

    @Override
    public Map<String, Object> getFavoriteVideos(Integer userId, int page, int pageSize) {
        int safePage = Math.max(1, page);
        int safeSize = Math.max(1, Math.min(pageSize, 48));
        int offset = (safePage - 1) * safeSize;

        List<VideoCardDto> items = videoMapper.getFavoriteVideos(userId, safeSize, offset);
        items.forEach(this::refreshCardUrls);
        long total = videoMapper.countFavoriteVideos(userId);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("items", items);
        res.put("total", total);
        res.put("page", safePage);
        res.put("pageSize", safeSize);
        res.put("hasMore", (long) safePage * safeSize < total);
        return res;
    }

    @Override
    public Map<String, Object> getRecommendedFeed(String category, List<Integer> excludeIds, int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 24));
        String cleanCategory = category == null ? "" : category.trim();
        List<Integer> cleanExclude = excludeIds == null ? List.of() :
                excludeIds.stream().filter(Objects::nonNull).distinct().toList();

        List<VideoCardDto> items = new ArrayList<>(
                videoMapper.getRecommendedCards(cleanCategory, cleanExclude, safeLimit));
        if (items.size() < safeLimit && !cleanExclude.isEmpty()) {
            List<Integer> alreadyPicked = items.stream().map(VideoCardDto::getVideoId).toList();
            int remaining = safeLimit - items.size();
            items.addAll(videoMapper.getRecommendedCards(cleanCategory, alreadyPicked, remaining));
        }
        items.forEach(this::refreshCardUrls);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("items", items);
        res.put("categories", videoMapper.listDistinctCategories());
        return res;
    }

    @Override
    public PlaybackAuthResponse getPlaybackAuthorization(Integer videoId, VideoPrincipal viewer) {
        Video video = videoMapper.getVideoById(videoId);
        if (video == null) {
            throw new IllegalArgumentException("视频不存在");
        }
        boolean offShelf = video.getStatus() != null && video.getStatus() == 1;
        if (offShelf && (viewer == null || !viewer.canManageVideo(video.getUploaderId()))) {
            throw new AccessDeniedException("该视频已下架，暂不可播放");
        }

        int sourceVersion = video.getSourceVersion() == null ? 1 : video.getSourceVersion();
        int activeVersion = video.getActiveHlsVersion() == null ? 0 : video.getActiveHlsVersion();
        boolean playable = activeVersion > 0 && "READY".equalsIgnoreCase(video.getHlsStatus());

        if (!playable) {
            // Never fall back to raw filePath when transcoding has not produced a ready HLS version.
            return new PlaybackAuthResponse(
                    video.getVideoId(),
                    false,
                    video.getHlsStatus(),
                    sourceVersion,
                    activeVersion,
                    List.of(),
                    null,
                    Map.of(),
                    null
            );
        }

        boolean allowHd = viewer != null && viewer.hasHdPermission();
        List<String> allowedQualities = allowHd ? List.of("480p", "1080p") : List.of("480p");
        Map<String, String> streams = new LinkedHashMap<>();
        streams.put("480p", video.getHls480pPath() != null
                ? video.getHls480pPath()
                : "/media/hls/" + video.getVideoId() + "/480p/index.m3u8");
        if (allowHd) {
            streams.put("1080p", video.getHls1080pPath() != null
                    ? video.getHls1080pPath()
                    : "/media/hls/" + video.getVideoId() + "/1080p/index.m3u8");
        }
        String masterUrl = video.getHlsMasterPath() != null
                ? video.getHlsMasterPath()
                : "/media/hls/" + video.getVideoId() + "/master.m3u8";

        return new PlaybackAuthResponse(
                video.getVideoId(),
                true,
                video.getHlsStatus(),
                sourceVersion,
                activeVersion,
                allowedQualities,
                masterUrl,
                streams,
                Instant.now().plus(playbackUrlTtl)
        );
    }

    @Override
    public VideoAccessResponse checkVideoAccess(Integer videoId, Integer userId, Integer roleId) {
        Video video = videoMapper.getVideoByIdIncludingDeleted(videoId);
        if (video == null) {
            return new VideoAccessResponse(false, false, videoId, null, null, false, false);
        }
        boolean deleted = Boolean.TRUE.equals(video.getDeleted());
        boolean isAdmin = Integer.valueOf(VideoPrincipal.ROLE_ADMIN).equals(roleId);
        boolean isOwner = userId != null && userId.equals(video.getUploaderId());
        boolean canManage = !deleted && (isAdmin || isOwner);
        boolean visible = !deleted && ((video.getStatus() == null || video.getStatus() == 0) || canManage);
        return new VideoAccessResponse(
                true,
                deleted,
                video.getVideoId(),
                video.getUploaderId(),
                video.getStatus(),
                visible,
                canManage
        );
    }

    private void enqueueTranscodeRequested(Integer videoId, int sourceVersion, String sourceKey) {
        outboxPublisherService.enqueue(
                transcodeRequestedTopic,
                "TranscodeRequested.v1",
                String.valueOf(videoId),
                "transcode:" + videoId + ":v" + sourceVersion + ":" + PROFILE_VERSION,
                Map.of(
                        "videoId", videoId,
                        "sourceVersion", sourceVersion,
                        "sourceKey", sourceKey == null ? "" : sourceKey,
                        "profileVersion", PROFILE_VERSION
                )
        );
    }

    private void enqueueMediaCleanup(Integer videoId, int oldVersion, String objectPrefix) {
        if (objectPrefix == null || objectPrefix.isBlank()) {
            return;
        }
        outboxPublisherService.enqueue(
                mediaCleanupTopic,
                "MediaCleanupRequested.v1",
                String.valueOf(videoId),
                "cleanup:" + videoId + ":v" + oldVersion + ":" + objectPrefix,
                Map.of(
                        "videoId", videoId,
                        "oldVersion", oldVersion,
                        "objectPrefix", objectPrefix
                )
        );
    }

    private String resolveSourceKey(String filePath) {
        if (filePath == null || filePath.isBlank()) {
            return "";
        }
        String owned = ossMediaStorage.extractOwnedObjectKey(filePath);
        return owned != null ? owned : filePath;
    }

    private String normalizeStoredMediaPath(String incoming, String existingRaw) {
        if (incoming == null || existingRaw == null) {
            return incoming;
        }
        String incomingKey = ossMediaStorage.extractOwnedObjectKey(incoming);
        String existingKey = ossMediaStorage.extractOwnedObjectKey(existingRaw);
        if (incomingKey != null && incomingKey.equals(existingKey)) {
            return existingRaw;
        }
        return incoming;
    }

    private String normalizeSort(String sort) {
        if (sort == null) return "latest";
        return switch (sort.trim().toLowerCase(Locale.ROOT)) {
            case "popular" -> "popular";
            case "random" -> "random";
            default -> "latest";
        };
    }

    private int computeRelatedScore(VideoCardDto cand, String curCat, Set<String> curTags, Integer curUploader) {
        int score = 0;
        if (!curCat.isEmpty() && curCat.equals(cand.getCategory())) {
            score += 40;
        }
        if (!curTags.isEmpty()) {
            Set<String> candTags = parseTags(cand.getTags());
            for (String t : candTags) {
                if (curTags.contains(t)) {
                    score += 25;
                }
            }
        }
        if (curUploader != null && curUploader.equals(cand.getUploaderId())) {
            score += 20;
        }
        return score;
    }

    private Set<String> parseTags(String raw) {
        if (raw == null || raw.isBlank()) {
            return Set.of();
        }
        Set<String> set = new HashSet<>();
        for (String part : raw.split("[,，、\\s#]+")) {
            String trimmed = part.trim().toLowerCase(Locale.ROOT);
            if (!trimmed.isEmpty()) {
                set.add(trimmed);
            }
        }
        return set;
    }

    private Video refreshUrls(Video video) {
        if (video == null) {
            return null;
        }
        video.setCoverImg(ossMediaStorage.refreshMediaUrl(video.getCoverImg()));
        video.setFilePath(ossMediaStorage.refreshMediaUrl(video.getFilePath()));
        return video;
    }

    private void refreshCardUrls(VideoCardDto card) {
        if (card == null) {
            return;
        }
        card.setCoverImg(ossMediaStorage.refreshMediaUrl(card.getCoverImg()));
        card.setFilePath(ossMediaStorage.refreshMediaUrl(card.getFilePath()));
        card.setUploaderAvatar(ossMediaStorage.refreshMediaUrl(card.getUploaderAvatar()));
    }

    private Map<String, Object> readHotFeedCache(String key) {
        try {
            String raw = redisTemplate.opsForValue().get(key);
            if (raw == null || raw.isBlank()) {
                return null;
            }
            return objectMapper.readValue(raw, new TypeReference<>() {});
        } catch (Exception e) {
            LOGGER.debug("Hot feed cache read miss/error for {}: {}", key, e.getMessage());
            return null;
        }
    }

    private void writeHotFeedCache(String key, Map<String, Object> value) {
        try {
            redisTemplate.opsForValue().set(key, objectMapper.writeValueAsString(value), hotFeedCacheTtl);
        } catch (Exception e) {
            LOGGER.debug("Hot feed cache write error for {}: {}", key, e.getMessage());
        }
    }

    private void evictHotFeedCache() {
        try {
            Set<String> keys = redisTemplate.keys(HOT_FEED_CACHE_PREFIX + "*");
            if (keys != null && !keys.isEmpty()) {
                redisTemplate.delete(keys);
            }
        } catch (Exception e) {
            LOGGER.debug("Hot feed cache eviction skipped: {}", e.getMessage());
        }
    }
}
