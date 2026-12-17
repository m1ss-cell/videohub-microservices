package com.videohub.business.service;

import com.videohub.business.mapper.BusinessMapper;
import com.videohub.business.pojo.BusinessModels.OutboxEvent;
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
public class BusinessOutboxService {
    private static final Logger LOGGER = LoggerFactory.getLogger(BusinessOutboxService.class);

    private final BusinessMapper mapper;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final int batchSize;

    public BusinessOutboxService(
            BusinessMapper mapper,
            KafkaTemplate<String, String> kafkaTemplate,
            ObjectMapper objectMapper,
            @Value("${videohub.outbox.batch-size:50}") int batchSize) {
        this.mapper = mapper;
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
        mapper.insertOutbox(event);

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
        List<OutboxEvent> pending = mapper.findPendingOutbox(batchSize);
        for (OutboxEvent e : pending) {
            publishSingle(e);
        }
    }

    public boolean publishSingle(OutboxEvent event) {
        try {
            kafkaTemplate.send(event.getTopic(), event.getAggregateId(), event.getPayload()).get(5, TimeUnit.SECONDS);
            mapper.markOutboxSent(event.getEventId());
            return true;
        } catch (Exception e) {
            String err = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            mapper.recordOutboxFailure(event.getEventId(), err.length() > 500 ? err.substring(0, 500) : err);
            LOGGER.warn("Failed to publish business outbox event {}: {}", event.getEventId(), err);
            return false;
        }
    }
}
