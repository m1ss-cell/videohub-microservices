package com.videohub.business.service;

import com.aliyun.oss.ClientBuilderConfiguration;
import com.aliyun.oss.HttpMethod;
import com.aliyun.oss.OSS;
import com.aliyun.oss.OSSClientBuilder;
import com.aliyun.oss.common.auth.DefaultCredentialProvider;
import com.aliyun.oss.common.comm.SignVersion;
import com.aliyun.oss.model.GeneratePresignedUrlRequest;
import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;

@Service
public class OssUrlSigner {
    private static final Duration URL_TTL = Duration.ofHours(2);

    private final String bucket;
    private final String bucketHost;
    private final OSS client;

    public OssUrlSigner(
            @Value("${videohub.oss.bucket:m1ss-video-hub}") String bucket,
            @Value("${videohub.oss.region:cn-guangzhou}") String region,
            @Value("${videohub.oss.endpoint:https://oss-cn-guangzhou.aliyuncs.com}") String endpoint,
            @Value("${videohub.oss.access-key-id:${OSS_ACCESS_KEY_ID:}}") String accessKeyId,
            @Value("${videohub.oss.access-key-secret:${OSS_ACCESS_KEY_SECRET:}}") String accessKeySecret) {
        this.bucket = bucket;
        this.bucketHost = bucket + ".oss-" + region + ".aliyuncs.com";
        if (accessKeyId == null || accessKeyId.isBlank() || accessKeySecret == null || accessKeySecret.isBlank()) {
            this.client = null;
            return;
        }
        ClientBuilderConfiguration cfg = new ClientBuilderConfiguration();
        cfg.setSignatureVersion(SignVersion.V4);
        this.client = OSSClientBuilder.create()
                .endpoint(endpoint)
                .region(region)
                .credentialsProvider(new DefaultCredentialProvider(accessKeyId, accessKeySecret))
                .clientConfiguration(cfg)
                .build();
    }

    public String signIfOwned(String url) {
        if (client == null || url == null || !url.startsWith("https://")) {
            return url;
        }
        try {
            URI uri = URI.create(url);
            String path = uri.getPath();
            if (!bucketHost.equalsIgnoreCase(uri.getHost()) || path == null || path.length() < 2) {
                return url;
            }
            GeneratePresignedUrlRequest req = new GeneratePresignedUrlRequest(bucket, path.substring(1), HttpMethod.GET);
            req.setExpiration(Date.from(Instant.now().plus(URL_TTL)));
            return client.generatePresignedUrl(req).toExternalForm();
        } catch (Exception ignored) {
            return url;
        }
    }

    @PreDestroy
    void shutdown() {
        if (client != null) {
            try {
                client.shutdown();
            } catch (Exception ignored) {
            }
        }
    }
}
