package com.videohub.mediaworker.service;

import com.videohub.mediaworker.pojo.MediaVariant;
import com.videohub.mediaworker.pojo.TranscodeJob;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Service
public class TranscodeEventPublisher {
    private static final Logger LOGGER = LoggerFactory.getLogger(TranscodeEventPublisher.class);

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final String startedTopic;
    private final String completedTopic;
    private final String failedTopic;

    public TranscodeEventPublisher(
            KafkaTemplate<String, String> kafkaTemplate,
            ObjectMapper objectMapper,
            @Value("${videohub.kafka.topics.transcode-started:videohub.transcode.started}") String startedTopic,
            @Value("${videohub.kafka.topics.transcode-completed:videohub.transcode.completed}") String completedTopic,
            @Value("${videohub.kafka.topics.transcode-failed:videohub.transcode.failed}") String failedTopic) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
        this.startedTopic = startedTopic;
        this.completedTopic = completedTopic;
        this.failedTopic = failedTopic;
    }

    public void publishStarted(TranscodeJob job) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("eventId", UUID.randomUUID().toString());
        payload.put("eventType", "TranscodeStarted.v1");
        payload.put("occurredAt", Instant.now().toString());
        payload.put("jobId", job.getJobId());
        payload.put("videoId", job.getVideoId());
        payload.put("sourceVersion", job.getSourceVersion());
        payload.put("attempt", job.getAttempt());
        send(startedTopic, String.valueOf(job.getVideoId()), payload);
    }

    public void publishCompleted(TranscodeJob job, List<MediaVariant> variants) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("eventId", UUID.randomUUID().toString());
        payload.put("eventType", "TranscodeCompleted.v1");
        payload.put("occurredAt", Instant.now().toString());
        payload.put("jobId", job.getJobId());
        payload.put("videoId", job.getVideoId());
        payload.put("sourceVersion", job.getSourceVersion());
        payload.put("attempt", job.getAttempt());
        payload.put("hls480pPath", "/media/hls/" + job.getVideoId() + "/480p/index.m3u8");
        payload.put("hls1080pPath", "/media/hls/" + job.getVideoId() + "/1080p/index.m3u8");
        payload.put("hlsMasterPath", "/media/hls/" + job.getVideoId() + "/master.m3u8");
        payload.put("variants", variants.stream().map(v -> Map.of(
                "quality", v.getQuality(),
                "width", v.getWidth(),
                "height", v.getHeight(),
                "playlistKey", v.getPlaylistKey(),
                "segmentCount", v.getSegmentCount()
        )).toList());
        send(completedTopic, String.valueOf(job.getVideoId()), payload);
    }

    public void publishFailed(TranscodeJob job, String failureStage, String errorCode, String errorMessage) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("eventId", UUID.randomUUID().toString());
        payload.put("eventType", "TranscodeFailed.v1");
        payload.put("occurredAt", Instant.now().toString());
        payload.put("jobId", job.getJobId());
        payload.put("videoId", job.getVideoId());
        payload.put("sourceVersion", job.getSourceVersion());
        payload.put("attempt", job.getAttempt());
        payload.put("failureStage", failureStage);
        payload.put("errorCode", errorCode);
        payload.put("errorMessage", errorMessage);
        send(failedTopic, String.valueOf(job.getVideoId()), payload);
    }

    private void send(String topic, String key, Map<String, Object> payload) {
        try {
            String json = objectMapper.writeValueAsString(payload);
            kafkaTemplate.send(topic, key, json).get(5, TimeUnit.SECONDS);
        } catch (Exception e) {
            LOGGER.warn("Failed to publish {} to {}: {}", payload.get("eventType"), topic, e.getMessage());
        }
    }
}
