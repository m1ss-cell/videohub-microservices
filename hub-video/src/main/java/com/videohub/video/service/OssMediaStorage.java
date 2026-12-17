package com.videohub.video.service;

import com.aliyun.oss.ClientBuilderConfiguration;
import com.aliyun.oss.HttpMethod;
import com.aliyun.oss.OSS;
import com.aliyun.oss.OSSClientBuilder;
import com.aliyun.oss.common.auth.DefaultCredentialProvider;
import com.aliyun.oss.common.comm.SignVersion;
import com.aliyun.oss.model.GeneratePresignedUrlRequest;
import com.aliyun.oss.model.ObjectMetadata;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;

@Service
public class OssMediaStorage {
    private static final Logger log = LoggerFactory.getLogger(OssMediaStorage.class);
    private static final Duration DEFAULT_READ_TTL = Duration.ofMinutes(15);

    private final String bucket;
    private final String bucketHost;
    private final String customHost;
    private final OSS client;

    public OssMediaStorage(
            @Value("${videohub.oss.bucket:m1ss-video-hub}") String bucket,
            @Value("${videohub.oss.region:cn-guangzhou}") String region,
            @Value("${videohub.oss.endpoint:https://oss-cn-guangzhou.aliyuncs.com}") String endpoint,
            @Value("${videohub.oss.cname:false}") boolean cname,
            @Value("${videohub.oss.access-key-id:}") String accessKeyId,
            @Value("${videohub.oss.access-key-secret:}") String accessKeySecret) {
        this.bucket = bucket;
        this.bucketHost = bucket + ".oss-" + region + ".aliyuncs.com";
        this.customHost = cname ? URI.create(endpoint).getHost() : null;
        if (accessKeyId == null || accessKeyId.isBlank() || accessKeySecret == null || accessKeySecret.isBlank()) {
            this.client = null;
            return;
        }
        ClientBuilderConfiguration configuration = new ClientBuilderConfiguration();
        configuration.setSignatureVersion(SignVersion.V4);
        configuration.setSupportCname(cname);
        this.client = OSSClientBuilder.create()
                .endpoint(endpoint)
                .region(region)
                .credentialsProvider(new DefaultCredentialProvider(accessKeyId, accessKeySecret))
                .clientConfiguration(configuration)
                .build();
    }

    public boolean isConfigured() {
        return client != null;
    }

    public void upload(String objectKey, MultipartFile file) throws IOException {
        ObjectMetadata metadata = new ObjectMetadata();
        metadata.setContentLength(file.getSize());
        metadata.setContentType(MediaTypeFactory.getMediaType(objectKey)
                .orElse(MediaType.APPLICATION_OCTET_STREAM).toString());
        metadata.setContentDisposition("inline");
        try (InputStream stream = file.getInputStream()) {
            client.putObject(bucket, objectKey, stream, metadata);
        }
    }

    public boolean doesObjectExist(String objectKey) {
        if (!isConfigured() || objectKey == null || objectKey.isBlank()) {
            return false;
        }
        return client.doesObjectExist(bucket, objectKey);
    }

    public Long getObjectContentLength(String objectKey) {
        if (!isConfigured() || objectKey == null || objectKey.isBlank()) {
            return null;
        }
        ObjectMetadata meta = client.getObjectMetadata(bucket, objectKey);
        return meta == null ? null : meta.getContentLength();
    }

    public URI presignPutUrl(String objectKey, String contentType, Duration ttl) {
        if (!isConfigured()) {
            return URI.create("https://" + bucketHost + "/" + objectKey);
        }
        GeneratePresignedUrlRequest req = new GeneratePresignedUrlRequest(bucket, objectKey, HttpMethod.PUT);
        req.setExpiration(Date.from(Instant.now().plus(ttl)));
        if (contentType != null && !contentType.isBlank()) {
            req.setContentType(contentType);
        }
        return URI.create(client.generatePresignedUrl(req).toExternalForm());
    }

    public URI signedUrl(String objectKey, HttpMethod method, Duration ttl) {
        GeneratePresignedUrlRequest request = new GeneratePresignedUrlRequest(bucket, objectKey, method);
        request.setExpiration(Date.from(Instant.now().plus(ttl == null ? DEFAULT_READ_TTL : ttl)));
        return URI.create(client.generatePresignedUrl(request).toExternalForm());
    }

    public String extractOwnedObjectKey(String urlOrPath) {
        if (urlOrPath == null || urlOrPath.isBlank()) {
            return null;
        }
        String trimmed = urlOrPath.trim();
        if (trimmed.startsWith("/media/")) {
            String rel = trimmed.substring("/media/".length());
            int qIdx = rel.indexOf('?');
            if (qIdx >= 0) {
                rel = rel.substring(0, qIdx);
            }
            if (rel.isBlank() || rel.contains("..") || rel.startsWith("/")) {
                return null;
            }
            return "media/" + rel;
        }
        if (!trimmed.startsWith("https://") && !trimmed.startsWith("http://")) {
            return null;
        }
        try {
            URI address = URI.create(trimmed);
            String host = address.getHost();
            String path = address.getPath();
            boolean ownedHost = bucketHost.equalsIgnoreCase(host)
                    || (customHost != null && customHost.equalsIgnoreCase(host));
            if (!ownedHost || path == null || path.length() < 2) {
                return null;
            }
            String key = path.substring(1);
            if (key.isBlank() || key.contains("..")) {
                return null;
            }
            return key;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public String refreshMediaUrl(String url) {
        if (!isConfigured() || url == null || !url.startsWith("https://")) {
            return url;
        }
        String key = extractOwnedObjectKey(url);
        if (key == null) {
            return url;
        }
        return signedUrl(key, HttpMethod.GET, DEFAULT_READ_TTL).toString();
    }

    @PreDestroy
    void shutdown() {
        if (client != null) {
            try {
                client.shutdown();
            } catch (Exception e) {
                log.debug("OSS client shutdown error: {}", e.getMessage());
            }
        }
    }
}
