package com.videohub.mediaworker.service;

import com.aliyun.oss.ClientBuilderConfiguration;
import com.aliyun.oss.OSS;
import com.aliyun.oss.OSSClientBuilder;
import com.aliyun.oss.common.auth.DefaultCredentialProvider;
import com.aliyun.oss.common.comm.SignVersion;
import com.aliyun.oss.model.DeleteObjectsRequest;
import com.aliyun.oss.model.GetObjectRequest;
import com.aliyun.oss.model.ListObjectsV2Request;
import com.aliyun.oss.model.ListObjectsV2Result;
import com.aliyun.oss.model.OSSObject;
import com.aliyun.oss.model.OSSObjectSummary;
import com.aliyun.oss.model.ObjectMetadata;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

@Service
public class WorkerOssClient {
    private static final Logger LOGGER = LoggerFactory.getLogger(WorkerOssClient.class);

    private final String bucket;
    private final OSS client;

    public WorkerOssClient(
            @Value("${videohub.oss.bucket:m1ss-video-hub}") String bucket,
            @Value("${videohub.oss.region:cn-guangzhou}") String region,
            @Value("${videohub.oss.endpoint:https://oss-cn-guangzhou.aliyuncs.com}") String endpoint,
            @Value("${videohub.oss.cname:false}") boolean cname,
            @Value("${videohub.oss.access-key-id:}") String accessKeyId,
            @Value("${videohub.oss.access-key-secret:}") String accessKeySecret) {
        this.bucket = bucket;
        if (accessKeyId == null || accessKeyId.isBlank() || accessKeySecret == null || accessKeySecret.isBlank()) {
            this.client = null;
            return;
        }
        ClientBuilderConfiguration cfg = new ClientBuilderConfiguration();
        cfg.setSignatureVersion(SignVersion.V4);
        cfg.setSupportCname(cname);
        this.client = OSSClientBuilder.create()
                .endpoint(endpoint)
                .region(region)
                .credentialsProvider(new DefaultCredentialProvider(accessKeyId, accessKeySecret))
                .clientConfiguration(cfg)
                .build();
    }

    public boolean isConfigured() {
        return client != null;
    }

    public boolean downloadObjectToFile(String objectKey, Path targetFile) {
        if (!isConfigured() || objectKey == null || objectKey.isBlank()) {
            return false;
        }
        try {
            if (targetFile.getParent() != null) {
                Files.createDirectories(targetFile.getParent());
            }
            if (!client.doesObjectExist(bucket, objectKey)) {
                return false;
            }
            try (OSSObject ossObject = client.getObject(new GetObjectRequest(bucket, objectKey));
                 InputStream in = ossObject.getObjectContent()) {
                Files.copy(in, targetFile, StandardCopyOption.REPLACE_EXISTING);
            }
            return Files.isRegularFile(targetFile) && Files.size(targetFile) > 0;
        } catch (Exception e) {
            LOGGER.warn("Failed to download OSS object {}: {}", objectKey, e.getMessage());
            return false;
        }
    }

    public void uploadLocalFile(String key, Path localFile, String contentType) throws IOException {
        if (!isConfigured() || key == null || key.isBlank() || localFile == null || !Files.isRegularFile(localFile)) {
            return;
        }
        ObjectMetadata metadata = new ObjectMetadata();
        metadata.setContentLength(Files.size(localFile));
        metadata.setContentType(contentType != null ? contentType : MediaType.APPLICATION_OCTET_STREAM_VALUE);
        metadata.setContentDisposition("inline");
        try (InputStream stream = Files.newInputStream(localFile)) {
            client.putObject(bucket, key, stream, metadata);
        }
    }

    public int deletePrefix(String prefix) {
        if (!isConfigured() || prefix == null || prefix.isBlank() || prefix.contains("..")) {
            return 0;
        }
        int deletedTotal = 0;
        try {
            String continuationToken = null;
            do {
                ListObjectsV2Request listReq = new ListObjectsV2Request(bucket)
                        .withPrefix(prefix)
                        .withMaxKeys(500);
                if (continuationToken != null) {
                    listReq.setContinuationToken(continuationToken);
                }
                ListObjectsV2Result result = client.listObjectsV2(listReq);
                List<String> keys = new ArrayList<>();
                if (result.getObjectSummaries() != null) {
                    for (OSSObjectSummary summary : result.getObjectSummaries()) {
                        keys.add(summary.getKey());
                    }
                }
                if (!keys.isEmpty()) {
                    client.deleteObjects(new DeleteObjectsRequest(bucket).withKeys(keys).withQuiet(true));
                    deletedTotal += keys.size();
                }
                continuationToken = result.isTruncated() ? result.getNextContinuationToken() : null;
            } while (continuationToken != null);
        } catch (Exception e) {
            LOGGER.warn("Failed to delete OSS prefix {}: {}", prefix, e.getMessage());
        }
        return deletedTotal;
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
