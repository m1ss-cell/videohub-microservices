package com.videohub.mediaworker.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaTopicConfig {

    @Bean
    public NewTopic transcodeRequestedTopic(
            @Value("${videohub.kafka.topics.transcode-requested:videohub.transcode.requested}") String name) {
        return TopicBuilder.name(name).partitions(1).replicas(1).build();
    }

    @Bean
    public NewTopic transcodeStartedTopic(
            @Value("${videohub.kafka.topics.transcode-started:videohub.transcode.started}") String name) {
        return TopicBuilder.name(name).partitions(1).replicas(1).build();
    }

    @Bean
    public NewTopic transcodeCompletedTopic(
            @Value("${videohub.kafka.topics.transcode-completed:videohub.transcode.completed}") String name) {
        return TopicBuilder.name(name).partitions(1).replicas(1).build();
    }

    @Bean
    public NewTopic transcodeFailedTopic(
            @Value("${videohub.kafka.topics.transcode-failed:videohub.transcode.failed}") String name) {
        return TopicBuilder.name(name).partitions(1).replicas(1).build();
    }

    @Bean
    public NewTopic mediaCleanupTopic(
            @Value("${videohub.kafka.topics.media-cleanup-requested:videohub.media.cleanup}") String name) {
        return TopicBuilder.name(name).partitions(1).replicas(1).build();
    }
}
