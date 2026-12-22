package com.dgb.cloudbox.messaging;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.time.LocalDateTime;

@Entity
@Table(name = "outbox_event")
@Getter
@NoArgsConstructor
public class OutboxEvent {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String eventId;
    private Long vmId;
    private int retryCount;
    private Instant publishedAt;
    @CreationTimestamp
    private LocalDateTime createdAt;

    public OutboxEvent(String eventId, Long vmId) {
        this.eventId = eventId;
        this.vmId = vmId;
    }

    public void markPublished() { publishedAt = Instant.now(); }
    public void recordFailure() { retryCount++; }
}
