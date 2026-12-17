package com.videohub.mediaworker.service;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

/**
 * Kafka consumer for transcode and cleanup requests.
 * With ack-mode=record, offsets are committed only after database persistence succeeds.
 */
@Service
public class WorkerKafkaConsumer {

    private final TranscodeWorkerService transcodeWorkerService;
    private final MediaCleanupService mediaCleanupService;

    public WorkerKafkaConsumer(
            TranscodeWorkerService transcodeWorkerService,
            MediaCleanupService mediaCleanupService) {
        this.transcodeWorkerService = transcodeWorkerService;
        this.mediaCleanupService = mediaCleanupService;
    }

    @KafkaListener(
            topics = "${videohub.kafka.topics.transcode-requested:videohub.transcode.requested}",
            autoStartup = "${videohub.kafka.listeners.enabled:true}")
    public void onTranscodeRequested(String message) {
        transcodeWorkerService.registerRequest(message);
    }

    @KafkaListener(
            topics = "${videohub.kafka.topics.media-cleanup-requested:videohub.media.cleanup}",
            autoStartup = "${videohub.kafka.listeners.enabled:true}")
    public void onMediaCleanupRequested(String message) {
        mediaCleanupService.registerCleanupRequest(message);
    }
}
