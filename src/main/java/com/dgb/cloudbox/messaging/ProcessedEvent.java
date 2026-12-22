package com.dgb.cloudbox.messaging;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "processed_event",
        uniqueConstraints = @UniqueConstraint(name = "uk_processed_event_event_id",
                columnNames = "event_id"))
public class ProcessedEvent {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, length = 36) // UUID string
    private String eventId;

    private Long vmId;          // for traceability when debugging
    private Instant processedAt;

    public ProcessedEvent(String eventId, Long vmId) {
        this.eventId = eventId;
        this.vmId = vmId;
        this.processedAt = Instant.now();
    }
}
