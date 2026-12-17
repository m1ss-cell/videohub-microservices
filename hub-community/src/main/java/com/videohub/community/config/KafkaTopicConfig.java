package com.videohub.community.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaTopicConfig {

    @Bean
    public NewTopic commentApprovedTopic(
            @Value("${videohub.kafka.topics.comment-approved:videohub.community.comment.approved}") String name) {
        return TopicBuilder.name(name).partitions(1).replicas(1).build();
    }

    @Bean
    public NewTopic scrollingApprovedTopic(
            @Value("${videohub.kafka.topics.scrolling-approved:videohub.community.scrolling.approved}") String name) {
        return TopicBuilder.name(name).partitions(1).replicas(1).build();
    }

    @Bean
    public NewTopic interactionChangedTopic(
            @Value("${videohub.kafka.topics.interaction-changed:videohub.community.interaction.changed}") String name) {
        return TopicBuilder.name(name).partitions(1).replicas(1).build();
    }

    @Bean
    public NewTopic followChangedTopic(
            @Value("${videohub.kafka.topics.follow-changed:videohub.follow.changed}") String name) {
        return TopicBuilder.name(name).partitions(1).replicas(1).build();
    }

    @Bean
    public NewTopic favoriteChangedTopic(
            @Value("${videohub.kafka.topics.favorite-changed:videohub.favorite.changed}") String name) {
        return TopicBuilder.name(name).partitions(1).replicas(1).build();
    }

    @Bean
    public NewTopic videoDeletedTopic(
            @Value("${videohub.kafka.topics.video-deleted:videohub.video.deleted}") String name) {
        return TopicBuilder.name(name).partitions(1).replicas(1).build();
    }

    @Bean
    public NewTopic cooperationChangedTopic(
            @Value("${videohub.kafka.topics.cooperation-changed:videohub.business.cooperation.changed}") String name) {
        return TopicBuilder.name(name).partitions(1).replicas(1).build();
    }
}
