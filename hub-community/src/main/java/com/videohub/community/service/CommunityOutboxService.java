package com.videohub.community.service;

import com.videohub.community.mapper.CommunitySupportMapper;
import com.videohub.community.pojo.CommunityContracts.OutboxEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Service
public class CommunityOutboxService {
    private static final Logger LOGGER = LoggerFactory.getLogger(CommunityOutboxService.class);

    private final CommunitySupportMapper supportMapper;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final int batchSize;

    public CommunityOutboxService(
            CommunitySupportMapper supportMapper,
            KafkaTemplate<String, String> kafkaTemplate,
            ObjectMapper objectMapper,
            @Value("${videohub.outbox.batch-size:50}") int batchSize) {
        this.supportMapper = supportMapper;
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
        this.batchSize = batchSize;
    }

    public String enqueue(String topic, String eventType, String aggregateId, String dedupKey, Map<String, Object> body) {
        String eventId = UUID.randomUUID().toString();
        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("eventId", eventId);
        envelope.put("eventType", eventType);
        envelope.put("occurredAt", Instant.now().toString());
        envelope.put("dedupKey", dedupKey);
        envelope.putAll(body);

        OutboxEvent event = new OutboxEvent();
        event.setEventId(eventId);
        event.setTopic(topic);
        event.setEventType(eventType);
        event.setAggregateId(aggregateId);
        event.setDedupKey(dedupKey);
        event.setPayload(objectMapper.writeValueAsString(envelope));
        supportMapper.insertOutbox(event);

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    Thread.startVirtualThread(() -> publishSingle(event));
                }
            });
        }
        return eventId;
    }

    @Scheduled(fixedDelayString = "${videohub.outbox.poll-interval-ms:5000}")
    public void flushPending() {
        List<OutboxEvent> pending = supportMapper.findPendingOutbox(batchSize);
        for (OutboxEvent event : pending) {
            publishSingle(event);
        }
    }

    public boolean publishSingle(OutboxEvent event) {
        try {
            kafkaTemplate.send(event.getTopic(), event.getAggregateId(), event.getPayload())
                    .get(5, TimeUnit.SECONDS);
            supportMapper.markOutboxSent(event.getEventId());
            return true;
        } catch (Exception e) {
            String err = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            if (err.length() > 500) {
                err = err.substring(0, 500);
            }
            supportMapper.recordOutboxFailure(event.getEventId(), err);
            LOGGER.warn("Failed to publish community outbox event {}: {}", event.getEventId(), err);
            return false;
        }
    }
}
