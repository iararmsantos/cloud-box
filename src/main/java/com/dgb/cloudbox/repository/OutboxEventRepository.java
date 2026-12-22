package com.dgb.cloudbox.repository;

import com.dgb.cloudbox.messaging.OutboxEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, Long> {
    long countByPublishedAtIsNull();

    @Query("select coalesce(sum(o.retryCount), 0) from OutboxEvent o")
    long totalFailedAttempts();

    @Query("select min(o.createdAt) from OutboxEvent o where o.publishedAt is null")
    Optional<Instant> oldestPendingCreatedAt();

    List<OutboxEvent> findTop50ByPublishedAtIsNullAndRetryCountLessThanOrderById(int maxRetries);
}
