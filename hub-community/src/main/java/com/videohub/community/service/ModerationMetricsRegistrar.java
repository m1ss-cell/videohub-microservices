package com.videohub.community.service;

import com.videohub.community.mapper.CommentMapper;
import com.videohub.community.mapper.ScrollingMapper;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * Exposes Prometheus gauge tracking the oldest pending moderation wait time in seconds.
 */
@Component
public class ModerationMetricsRegistrar {

    public ModerationMetricsRegistrar(
            MeterRegistry registry,
            CommentMapper commentMapper,
            ScrollingMapper scrollingMapper) {
        Gauge.builder("videohub.community.moderation.oldest.pending.seconds", () -> {
                    LocalDateTime oldestComment = safeQuery(commentMapper::findOldestPendingTime);
                    LocalDateTime oldestScrolling = safeQuery(scrollingMapper::findOldestPendingTime);
                    LocalDateTime oldest = earliest(oldestComment, oldestScrolling);
                    if (oldest == null) {
                        return 0.0;
                    }
                    long seconds = Duration.between(oldest, LocalDateTime.now()).getSeconds();
                    return (double) Math.max(0L, seconds);
                })
                .description("Longest wait duration in seconds among pending comments and danmaku")
                .register(registry);
    }

    @FunctionalInterface
    private interface TimeSupplier {
        LocalDateTime get();
    }

    private static LocalDateTime safeQuery(TimeSupplier supplier) {
        try {
            return supplier.get();
        } catch (Exception e) {
            return null;
        }
    }

    private static LocalDateTime earliest(LocalDateTime a, LocalDateTime b) {
        if (a == null) return b;
        if (b == null) return a;
        return a.isBefore(b) ? a : b;
    }
}
