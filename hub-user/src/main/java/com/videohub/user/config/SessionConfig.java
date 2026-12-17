package com.videohub.user.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.session.config.SessionRepositoryCustomizer;
import org.springframework.session.data.redis.RedisIndexedSessionRepository;
import org.springframework.session.data.redis.config.annotation.web.http.EnableRedisIndexedHttpSession;

@Configuration
@EnableRedisIndexedHttpSession(maxInactiveIntervalInSeconds = 604800)
public class SessionConfig {

    @Bean
    public SessionRepositoryCustomizer<RedisIndexedSessionRepository> redisSessionNamespaceCustomizer(
            @Value("${spring.session.redis.namespace:videohub:local:session}") String namespace) {
        return repository -> repository.setRedisKeyNamespace(namespace);
    }
}
