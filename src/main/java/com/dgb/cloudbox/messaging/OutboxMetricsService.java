package com.dgb.cloudbox.messaging;

import com.dgb.cloudbox.repository.OutboxEventRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;

@Slf4j
@Service
public class OutboxMetricsService {

    private final OutboxEventRepository outboxRepository;

    public OutboxMetricsService(OutboxEventRepository outboxRepository) {
        this.outboxRepository = outboxRepository;
    }

    public OutboxMetricsResponse getMetrics() {
        long age = outboxRepository.oldestPendingCreatedAt()
                .map(created -> Duration.between(created, Instant.now()).toSeconds())
                .orElse(0L);

        return new OutboxMetricsResponse(
                outboxRepository.countByPublishedAtIsNull(),
                outboxRepository.totalFailedAttempts(),
                age);
    }

    @Scheduled(fixedDelay = 600_000)
    public void logMetrics() {
        log.info("Outbox metrics: {}", getMetrics());
    }
}
