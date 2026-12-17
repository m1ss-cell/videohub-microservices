package com.videohub.video.controller;

import com.aliyun.oss.ClientException;
import com.aliyun.oss.HttpMethod;
import com.aliyun.oss.OSSException;
import com.videohub.video.mapper.VideoMapper;
import com.videohub.video.pojo.Result;
import com.videohub.video.pojo.Video;
import com.videohub.video.pojo.VideoContracts.UploadCompleteRequest;
import com.videohub.video.pojo.VideoContracts.UploadCompleteResponse;
import com.videohub.video.pojo.VideoContracts.UploadInitRequest;
import com.videohub.video.pojo.VideoContracts.UploadInitResponse;
import com.videohub.video.security.VideoAuthContext;
import com.videohub.video.security.VideoPrincipal;
import com.videohub.video.service.MediaUploadService;
import com.videohub.video.service.OssMediaStorage;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

@RestController
public class MediaController {
    private static final Logger LOGGER = LoggerFactory.getLogger(MediaController.class);
    private static final String MEDIA_PATH = "/media/";
    private static final Set<String> IMAGE_EXTENSIONS = Set.of(
            "jpg", "jpeg", "png", "gif", "webp", "bmp", "avif", "ico");
    private static final Set<String> VIDEO_EXTENSIONS = Set.of(
            "mp4", "m4v", "mov", "webm", "avi", "mkv", "mpg", "mpeg");
    private static final Pattern STORED_FILENAME = Pattern.compile(
            "[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}\\.[a-z0-9]+");
    private static final Pattern HLS_FILENAME = Pattern.compile(
            "(?:index\\.m3u8|seg_[0-9]{3,6}\\.ts)");

    private final OssMediaStorage storage;
    private final MediaUploadService mediaUploadService;
    private final VideoMapper videoMapper;
    private final Path localHlsRoot;
    private final Duration playbackUrlTtl;

    public MediaController(
            OssMediaStorage storage,
            MediaUploadService mediaUploadService,
            VideoMapper videoMapper,
            @Value("${videohub.media.local-hls-root:${java.io.tmpdir}/videohub-hls}") String localHlsRoot,
            @Value("${videohub.media.playback-url-ttl:15m}") Duration playbackUrlTtl) {
        this.storage = storage;
        this.mediaUploadService = mediaUploadService;
        this.videoMapper = videoMapper;
        this.localHlsRoot = Path.of(localHlsRoot).toAbsolutePath().normalize();
        this.playbackUrlTtl = playbackUrlTtl;
    }

    @PostMapping("/upload")
    public Result<String> upload(@RequestParam("file") MultipartFile file) {
        VideoAuthContext.requireCurrentUser();
        if (file == null || file.isEmpty()) {
            return Result.error("请选择要上传的文件");
        }
        String originalFilename = file.getOriginalFilename();
        int extensionStart = originalFilename == null ? -1 : originalFilename.lastIndexOf('.');
        String extension = extensionStart < 0 ? "" :
                originalFilename.substring(extensionStart + 1).toLowerCase(Locale.ROOT);
        boolean isImage = IMAGE_EXTENSIONS.contains(extension);
        boolean isVideo = VIDEO_EXTENSIONS.contains(extension);
        if (!isImage && !isVideo) {
            return Result.error("不支持的图片或视频格式");
        }
        if (!storage.isConfigured()) {
            return Result.error("尚未配置 OSS 访问凭据");
        }
        String filename = UUID.randomUUID() + "." + extension;
        String objectKey = isVideo ? ("raw-videos/" + filename) : ("media/" + filename);
        try {
            storage.upload(objectKey, file);
        } catch (OSSException exception) {
            LOGGER.warn("OSS upload rejected: code={}, requestId={}", exception.getErrorCode(), exception.getRequestId());
            return Result.error("OSS 上传失败 (" + exception.getErrorCode() + ")");
        } catch (ClientException | IOException exception) {
            LOGGER.warn("OSS upload failed: {}", exception.getClass().getSimpleName());
            return Result.error("文件上传失败，请检查 OSS 连接后重试");
        }
        return Result.success(isVideo ? objectKey : (MEDIA_PATH + filename));
    }

    @PostMapping("/media/uploads")
    public Result<UploadInitResponse> initDirectUpload(@RequestBody UploadInitRequest request) {
        VideoPrincipal current = VideoAuthContext.requireCurrentUser();
        return Result.success(mediaUploadService.initUpload(request, current.userId()));
    }

    @PostMapping("/media/uploads/{id}/complete")
    public Result<UploadCompleteResponse> completeDirectUpload(
            @PathVariable("id") String uploadId,
            @RequestBody(required = false) UploadCompleteRequest request) {
        VideoPrincipal current = VideoAuthContext.requireCurrentUser();
        return Result.success(mediaUploadService.completeUpload(uploadId, request, current.userId()));
    }

    @RequestMapping(path = MEDIA_PATH + "{filename}", method = {RequestMethod.GET, RequestMethod.HEAD})
    public ResponseEntity<Void> media(@PathVariable String filename, HttpServletRequest request) {
        if (!STORED_FILENAME.matcher(filename).matches()) {
            return ResponseEntity.notFound().build();
        }
        String ext = filename.substring(filename.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        // Never allow raw video sources to be accessed via the public /media/{filename} image endpoint.
        if (VIDEO_EXTENSIONS.contains(ext) || !IMAGE_EXTENSIONS.contains(ext)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        if (!storage.isConfigured()) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build();
        }
        HttpMethod method = "HEAD".equals(request.getMethod()) ? HttpMethod.HEAD : HttpMethod.GET;
        return ResponseEntity.status(HttpStatus.TEMPORARY_REDIRECT)
                .location(storage.signedUrl("media/" + filename, method, playbackUrlTtl))
                .cacheControl(CacheControl.noStore())
                .build();
    }

    @RequestMapping(path = "/media/hls/{videoId}/master.m3u8", method = {RequestMethod.GET, RequestMethod.HEAD})
    public ResponseEntity<byte[]> hlsMasterPlaylist(@PathVariable Integer videoId) {
        Video video = videoMapper.getVideoById(videoId);
        if (video == null) {
            return ResponseEntity.notFound().build();
        }
        VideoPrincipal current = VideoAuthContext.currentUserOrNull();
        if (!canViewVideo(video, current)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        int activeVersion = video.getActiveHlsVersion() == null ? 0 : video.getActiveHlsVersion();
        if (activeVersion <= 0 || !"READY".equalsIgnoreCase(video.getHlsStatus())) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
        boolean allowHd = current != null && current.hasHdPermission();
        byte[] content = buildMasterPlaylistContent(allowHd).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_TYPE, "application/vnd.apple.mpegurl;charset=UTF-8")
                .cacheControl(CacheControl.noStore())
                .body(content);
    }

    @RequestMapping(path = "/media/hls/{videoId}/{quality}/{filename}", method = {RequestMethod.GET, RequestMethod.HEAD})
    public ResponseEntity<?> hlsStreamAsset(
            @PathVariable Integer videoId,
            @PathVariable String quality,
            @PathVariable String filename,
            HttpServletRequest request) {
        String normQuality = quality == null ? "" : quality.toLowerCase(Locale.ROOT);
        if ((!"480p".equals(normQuality) && !"1080p".equals(normQuality))
                || filename == null
                || !HLS_FILENAME.matcher(filename).matches()) {
            return ResponseEntity.notFound().build();
        }

        Video video = videoMapper.getVideoById(videoId);
        if (video == null) {
            return ResponseEntity.notFound().build();
        }
        VideoPrincipal current = VideoAuthContext.currentUserOrNull();
        if (!canViewVideo(video, current)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        if ("1080p".equals(normQuality) && (current == null || !current.hasHdPermission())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        int activeVersion = video.getActiveHlsVersion() == null ? 0 : video.getActiveHlsVersion();
        if (activeVersion <= 0 || !"READY".equalsIgnoreCase(video.getHlsStatus())) {
            return ResponseEntity.notFound().build();
        }

        // Check local HLS staging directory first (supports local tests & same-host serving).
        Path versionedLocal = localHlsRoot.resolve(String.valueOf(videoId))
                .resolve("v" + activeVersion).resolve(normQuality).resolve(filename).normalize();
        Path legacyLocal = localHlsRoot.resolve(String.valueOf(videoId))
                .resolve(normQuality).resolve(filename).normalize();
        Path resolved = null;
        if (versionedLocal.startsWith(localHlsRoot) && Files.isRegularFile(versionedLocal)) {
            resolved = versionedLocal;
        } else if (legacyLocal.startsWith(localHlsRoot) && Files.isRegularFile(legacyLocal)) {
            resolved = legacyLocal;
        }

        if (resolved != null) {
            boolean isPlaylist = filename.endsWith(".m3u8");
            String contentType = isPlaylist
                    ? "application/vnd.apple.mpegurl;charset=UTF-8"
                    : "video/mp2t";
            CacheControl cacheControl = (isPlaylist || "1080p".equals(normQuality))
                    ? CacheControl.noStore()
                    : CacheControl.maxAge(Duration.ofMinutes(5)).cachePrivate();
            Resource resource = new FileSystemResource(resolved);
            return ResponseEntity.ok()
                    .contentType(MediaType.parseMediaType(contentType))
                    .cacheControl(cacheControl)
                    .body(resource);
        }

        if (storage.isConfigured()) {
            HttpMethod method = "HEAD".equals(request.getMethod()) ? HttpMethod.HEAD : HttpMethod.GET;
            String versionedKey = "media/hls/" + videoId + "/v" + activeVersion + "/" + normQuality + "/" + filename;
            String legacyKey = "media/hls/" + videoId + "/" + normQuality + "/" + filename;
            String objectKey = storage.doesObjectExist(versionedKey) ? versionedKey : legacyKey;
            return ResponseEntity.status(HttpStatus.TEMPORARY_REDIRECT)
                    .location(storage.signedUrl(objectKey, method, playbackUrlTtl))
                    .cacheControl(CacheControl.noStore())
                    .build();
        }

        return ResponseEntity.notFound().build();
    }

    private boolean canViewVideo(Video video, VideoPrincipal current) {
        if (video.getStatus() == null || video.getStatus() == 0) {
            return true;
        }
        return current != null && current.canManageVideo(video.getUploaderId());
    }

    private String buildMasterPlaylistContent(boolean allowHd) {
        StringBuilder sb = new StringBuilder();
        sb.append("#EXTM3U\n");
        sb.append("#EXT-X-VERSION:3\n");
        sb.append("#EXT-X-STREAM-INF:BANDWIDTH=1200000,RESOLUTION=854x480,NAME=\"480P\"\n");
        sb.append("480p/index.m3u8\n");
        if (allowHd) {
            sb.append("#EXT-X-STREAM-INF:BANDWIDTH=4500000,RESOLUTION=1920x1080,NAME=\"1080P\"\n");
            sb.append("1080p/index.m3u8\n");
        }
        return sb.toString();
    }
}
