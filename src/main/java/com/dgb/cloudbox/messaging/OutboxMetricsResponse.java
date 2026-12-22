package com.dgb.cloudbox.messaging;

public record OutboxMetricsResponse(
        long pendingEvents,
        long failedAttempts,
        long oldestPendingAgeSeconds) {
}
