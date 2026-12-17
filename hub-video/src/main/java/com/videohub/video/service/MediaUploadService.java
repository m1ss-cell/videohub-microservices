package com.videohub.video.service;

import com.videohub.video.mapper.MediaUploadAssetMapper;
import com.videohub.video.pojo.VideoContracts.MediaUploadAsset;
import com.videohub.video.pojo.VideoContracts.UploadCompleteRequest;
import com.videohub.video.pojo.VideoContracts.UploadCompleteResponse;
import com.videohub.video.pojo.VideoContracts.UploadInitRequest;
import com.videohub.video.pojo.VideoContracts.UploadInitResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class MediaUploadService {
    public static final String PURPOSE_VIDEO_SOURCE = "VIDEO_SOURCE";
    public static final String PURPOSE_COVER_IMAGE = "COVER_IMAGE";
    public static final String PURPOSE_AVATAR_IMAGE = "AVATAR_IMAGE";
    public static final String PURPOSE_AD_COVER = "AD_COVER";

    private static final Set<String> IMAGE_PURPOSES = Set.of(PURPOSE_COVER_IMAGE, PURPOSE_AVATAR_IMAGE, PURPOSE_AD_COVER);
    private static final Set<String> IMAGE_EXTENSIONS = Set.of("jpg", "jpeg", "png", "gif", "webp", "bmp", "avif");
    private static final Set<String> VIDEO_EXTENSIONS = Set.of("mp4", "m4v", "mov", "webm", "avi", "mkv", "mpg", "mpeg");

    private static final long MAX_IMAGE_BYTES = 20L * 1024 * 1024;
    private static final long MAX_VIDEO_BYTES = 2L * 1024 * 1024 * 1024;

    private final MediaUploadAssetMapper assetMapper;
    private final OssMediaStorage ossMediaStorage;
    private final Duration uploadUrlTtl;

    public MediaUploadService(
            MediaUploadAssetMapper assetMapper,
            OssMediaStorage ossMediaStorage,
            @Value("${videohub.media.upload-url-ttl:15m}") Duration uploadUrlTtl) {
        this.assetMapper = assetMapper;
        this.ossMediaStorage = ossMediaStorage;
        this.uploadUrlTtl = uploadUrlTtl;
    }

    @Transactional
    public UploadInitResponse initUpload(UploadInitRequest req, Integer uploaderId) {
        if (req == null) {
            throw new IllegalArgumentException("上传参数不能为空");
        }
        String purpose = req.purpose() == null ? "" : req.purpose().strip().toUpperCase(Locale.ROOT);
        boolean isVideo = PURPOSE_VIDEO_SOURCE.equals(purpose);
        boolean isImage = IMAGE_PURPOSES.contains(purpose);
        if (!isVideo && !isImage) {
            throw new IllegalArgumentException("不支持的上传用途: " + purpose);
        }

        if (req.size() == null || req.size() <= 0) {
            throw new IllegalArgumentException("文件大小必须大于 0");
        }
        long maxAllowed = isVideo ? MAX_VIDEO_BYTES : MAX_IMAGE_BYTES;
        if (req.size() > maxAllowed) {
            throw new IllegalArgumentException("文件大小超过限制");
        }

        String contentType = req.contentType() == null ? "" : req.contentType().strip().toLowerCase(Locale.ROOT);
        if (isVideo && !contentType.startsWith("video/")) {
            throw new IllegalArgumentException("视频原片必须为 video/* 媒体类型");
        }
        if (isImage && !contentType.startsWith("image/")) {
            throw new IllegalArgumentException("图片资源必须为 image/* 媒体类型");
        }

        String ext = extractExtension(req.filename(), isVideo ? "mp4" : "png");
        if (isVideo && !VIDEO_EXTENSIONS.contains(ext)) {
            throw new IllegalArgumentException("不支持的视频文件后缀: " + ext);
        }
        if (isImage && !IMAGE_EXTENSIONS.contains(ext)) {
            throw new IllegalArgumentException("不支持的图片文件后缀: " + ext);
        }

        String uploadId = UUID.randomUUID().toString();
        // Separate private source video prefix from public image prefix.
        String objectKey = isVideo
                ? "raw-videos/" + uploadId + "." + ext
                : "media/" + uploadId + "." + ext;

        Instant expiresAt = Instant.now().plus(uploadUrlTtl);
        MediaUploadAsset asset = new MediaUploadAsset();
        asset.setUploadId(uploadId);
        asset.setUploaderId(uploaderId);
        asset.setPurpose(purpose);
        asset.setObjectKey(objectKey);
        asset.setContentType(contentType);
        asset.setExpectedSize(req.size());
        asset.setExpiresAt(LocalDateTime.ofInstant(expiresAt, ZoneId.systemDefault()));
        assetMapper.insert(asset);

        URI presigned = ossMediaStorage.presignPutUrl(objectKey, contentType, uploadUrlTtl);
        return new UploadInitResponse(
                uploadId,
                purpose,
                objectKey,
                presigned.toString(),
                "PUT",
                Map.of("Content-Type", contentType),
                expiresAt
        );
    }

    @Transactional
    public UploadCompleteResponse completeUpload(String uploadId, UploadCompleteRequest req, Integer uploaderId) {
        if (uploadId == null || uploadId.isBlank()) {
            throw new IllegalArgumentException("缺少上传编号");
        }
        MediaUploadAsset asset = assetMapper.findByUploadId(uploadId.strip());
        if (asset == null) {
            throw new IllegalArgumentException("上传记录不存在");
        }
        if (!uploaderId.equals(asset.getUploaderId())) {
            throw new AccessDeniedException("无权限确认他人的上传任务");
        }
        if ("COMPLETED".equals(asset.getStatus()) && asset.getAssetId() != null) {
            return new UploadCompleteResponse(
                    asset.getAssetId(),
                    asset.getUploadId(),
                    asset.getPurpose(),
                    asset.getObjectKey(),
                    toMediaPath(asset)
            );
        }
        if (asset.getExpiresAt() != null && asset.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException("上传授权已过期，请重新申请");
        }

        long reportedSize = (req != null && req.actualSize() != null) ? req.actualSize() : asset.getExpectedSize();
        if (reportedSize <= 0 || reportedSize != asset.getExpectedSize()) {
            throw new IllegalArgumentException("文件大小校验失败");
        }

        if (ossMediaStorage.isConfigured()) {
            if (!ossMediaStorage.doesObjectExist(asset.getObjectKey())) {
                throw new IllegalArgumentException("OSS 中未找到已上传对象，请确认上传完成后重试");
            }
            Long actualOssSize = ossMediaStorage.getObjectContentLength(asset.getObjectKey());
            if (actualOssSize != null && actualOssSize != asset.getExpectedSize()) {
                throw new IllegalArgumentException("OSS 对象大小与声明不一致");
            }
        }

        String assetId = "asset_" + UUID.randomUUID().toString().replace("-", "");
        String checksum = req == null ? null : req.checksum();
        int updated = assetMapper.markCompleted(asset.getUploadId(), assetId, reportedSize, checksum);
        if (updated == 0) {
            MediaUploadAsset reloaded = assetMapper.findByUploadId(asset.getUploadId());
            if (reloaded != null && "COMPLETED".equals(reloaded.getStatus())) {
                return new UploadCompleteResponse(
                        reloaded.getAssetId(),
                        reloaded.getUploadId(),
                        reloaded.getPurpose(),
                        reloaded.getObjectKey(),
                        toMediaPath(reloaded)
                );
            }
            throw new IllegalArgumentException("上传状态已变更，无法重复确认");
        }

        return new UploadCompleteResponse(
                assetId,
                asset.getUploadId(),
                asset.getPurpose(),
                asset.getObjectKey(),
                toMediaPath(asset)
        );
    }

    public MediaUploadAsset requireCompletedAsset(String assetId, Integer uploaderId, String expectedPurpose) {
        MediaUploadAsset asset = assetMapper.findByAssetId(assetId);
        if (asset == null || !"COMPLETED".equals(asset.getStatus())) {
            throw new IllegalArgumentException("引用的媒体资产不存在或尚未完成校验");
        }
        if (!uploaderId.equals(asset.getUploaderId())) {
            throw new AccessDeniedException("无权限引用他人的媒体资产");
        }
        if (expectedPurpose != null && !expectedPurpose.equals(asset.getPurpose())) {
            throw new IllegalArgumentException("媒体资产用途不匹配");
        }
        return asset;
    }

    private String toMediaPath(MediaUploadAsset asset) {
        if (PURPOSE_VIDEO_SOURCE.equals(asset.getPurpose())) {
            // Private raw source object key (never served via public /media/{filename}).
            return asset.getObjectKey();
        }
        if (asset.getObjectKey().startsWith("media/")) {
            return "/" + asset.getObjectKey();
        }
        return "/" + asset.getObjectKey();
    }

    private String extractExtension(String filename, String fallback) {
        if (filename == null || filename.isBlank()) {
            return fallback;
        }
        int dot = filename.lastIndexOf('.');
        if (dot < 0 || dot == filename.length() - 1) {
            return fallback;
        }
        return filename.substring(dot + 1).strip().toLowerCase(Locale.ROOT);
    }
}
