package com.dgb.cloudbox.messaging;

import com.dgb.cloudbox.config.RabbitConfig;
import com.dgb.cloudbox.entity.VirtualMachine;
import com.dgb.cloudbox.repository.OutboxEventRepository;
import com.dgb.cloudbox.repository.VmRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import java.util.concurrent.TimeUnit;

@Slf4j
@Component
@RequiredArgsConstructor
public class OutboxPublisher {
    private final OutboxEventRepository outboxRepository;
    private final VmRepository vmRepository;
    // RabbitTemplate is Spring's high-level client for sending messages.
    // It plays the same role for RabbitMQ that JdbcTemplate plays for SQL
    private final RabbitTemplate rabbitTemplate;

    /**
     * Publishes pending outbox events to RabbitMQ.
     *
     * Runs 5 seconds after the previous run finishes and handles up to 50 events,
     * oldest first. An event is marked as published only when the broker confirms it.
     * Failed attempts increment retry_count, and events that reach 10 failures
     * are no longer picked up.
     *
     * Delivery is at-least-once: a message can be sent more than once, so the
     * consumer must ignore duplicate event ids.
     */
    @Scheduled(fixedDelay = 50000)
    public void publishPending() {
        for (OutboxEvent event : outboxRepository
                .findTop50ByPublishedAtIsNullAndRetryCountLessThanOrderById(10)) {
            try {
                // Build the message from the VM's current data
                VirtualMachine vm = vmRepository.findById(event.getVmId()).orElseThrow();
                var command = new ProvisionVmCommand(event.getEventId(), vm.getId(),
                        vm.getCustomerId(), vm.getCpuCores(), vm.getMemoryGb());

                // Links the broker's confirmation to this specific message
                var correlation = new CorrelationData(event.getEventId());

                rabbitTemplate.convertAndSend(RabbitConfig.EXCHANGE,
                        RabbitConfig.ROUTING_KEY, command, correlation);

                // Wait up to 5 seconds for the broker to confirm
                var confirm = correlation.getFuture().get(5, TimeUnit.SECONDS);

                // A returned message means it couldn't be routed to any queue,
                // even if the broker acknowledged it
                if (!confirm.ack() || correlation.getReturned() != null) {
                    throw new IllegalStateException("Broker did not accept the message");
                }
                event.markPublished();
            } catch (InterruptedException e) {
                // The thread was asked to stop: restore the flag and exit.
                // The event stays pending and doesn't count as a failure.
                Thread.currentThread().interrupt();
                return;
            } catch (Exception e) {
                // Keep the event pending so a later run can try again
                event.recordFailure();
                log.warn("Publish failed: eventId={}, retryCount={}",
                        event.getEventId(), event.getRetryCount(), e);
            }
            // Persist the result, whether it succeeded or failed
            outboxRepository.save(event);
        }
    }
}
