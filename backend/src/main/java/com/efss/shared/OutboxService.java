package com.efss.shared;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Transactional Outbox Pattern + Relay Worker + DLQ (Section 3.5.1, 3.7.2, Table 4.10).
 * Ensures cache invalidation, WebSocket realtime broadcasts, and RabbitMQ events are never lost.
 */
@Service
public class OutboxService {
    private static final Logger log = LoggerFactory.getLogger(OutboxService.class);
    private static final int MAX_RETRIES = 3;

    private final OutboxMessageRepository repository;
    private final ObjectMapper objectMapper;
    private final RealtimeEventPublisher realtimePublisher;
    private final CacheService cacheService;
    private final DistributedLockService lockService;
    private final RabbitTemplate rabbitTemplate;
    private final boolean rabbitEnabled;

    public OutboxService(
            OutboxMessageRepository repository,
            ObjectMapper objectMapper,
            RealtimeEventPublisher realtimePublisher,
            CacheService cacheService,
            DistributedLockService lockService,
            ObjectProvider<RabbitTemplate> rabbitProvider,
            @Value("${efss.rabbitmq.enabled:false}") boolean rabbitEnabled
    ) {
        this.repository = repository;
        this.objectMapper = objectMapper;
        this.realtimePublisher = realtimePublisher;
        this.cacheService = cacheService;
        this.lockService = lockService;
        this.rabbitTemplate = rabbitProvider.getIfAvailable();
        this.rabbitEnabled = rabbitEnabled;
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public void enqueue(String aggregateType, String aggregateId, String eventType, Map<String, Object> payload) {
        try {
            OutboxMessageEntity msg = new OutboxMessageEntity();
            msg.setAggregateType(aggregateType);
            msg.setAggregateId(aggregateId);
            msg.setEventType(eventType);
            msg.setPayload(objectMapper.writeValueAsString(payload));
            msg.setStatus("PENDING");
            msg.setCreatedAt(Instant.now());
            repository.save(msg);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to serialize outbox payload", e);
        }
    }

    @Scheduled(fixedDelay = 1000)
    public void relayPendingMessages() {
        lockService.executeWithLock("worker:outbox-relay", Duration.ofSeconds(5), this::processBatch);
    }

    public void processBatch() {
        List<OutboxMessageEntity> batch = repository.findByStatusInOrderByCreatedAtAsc(
                List.of("PENDING", "FAILED"), PageRequest.of(0, 50));
        if (batch.isEmpty()) return;

        for (OutboxMessageEntity msg : batch) {
            try {
                Map<String, Object> data = objectMapper.readValue(msg.getPayload(), new TypeReference<>() {});
                // 1. Push realtime update over WebSocket (<= 2s latency - NFR-05)
                // Note: Read-cache eviction is performed deterministically in afterCommit() on write transactions.
                realtimePublisher.emitEvent(msg.getEventType(), data);

                // 2. Publish to RabbitMQ if enabled
                if (rabbitEnabled && rabbitTemplate != null) {
                    rabbitTemplate.convertAndSend(RabbitMqConfig.EFSS_EXCHANGE, "outbox." + msg.getEventType(), msg.getPayload());
                }

                msg.setStatus("PUBLISHED");
                msg.setProcessedAt(Instant.now());
                msg.setLastError(null);
            } catch (Exception ex) {
                int nextRetry = msg.getRetryCount() + 1;
                msg.setRetryCount(nextRetry);
                msg.setLastError(ex.getMessage());
                if (nextRetry >= MAX_RETRIES) {
                    msg.setStatus("DLQ");
                    log.error("Outbox message #{} moved to DLQ after {} retries: {}", msg.getId(), nextRetry, ex.getMessage());
                } else {
                    msg.setStatus("FAILED");
                }
            }
            repository.save(msg);
        }
    }

    public Map<String, Object> getStats() {
        return Map.of(
                "pending", repository.countByStatus("PENDING"),
                "published", repository.countByStatus("PUBLISHED"),
                "failed", repository.countByStatus("FAILED"),
                "dlq", repository.countByStatus("DLQ"),
                "rabbitEnabled", rabbitEnabled
        );
    }
}
