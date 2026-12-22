package com.dgb.cloudbox.messaging;

import com.dgb.cloudbox.config.RabbitConfig;
import com.dgb.cloudbox.repository.ProcessedEventRepository;
import com.dgb.cloudbox.service.VmService;
import lombok.extern.slf4j.Slf4j;
import org.apache.coyote.BadRequestException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

@Slf4j
@Component // Spring manages it, so the container can find @RabbitListener methods
public class VmProvisioningListener {

    private final VmService vmService;
    private final ProcessedEventRepository processedEventRepository;

    public VmProvisioningListener(VmService vmService, ProcessedEventRepository processedEventRepository) {
        this.vmService = vmService;
        this.processedEventRepository = processedEventRepository;
    }

    /**
     * Subscribes to the queue declared in RabbitConfig. The parameter type tells
     * the JSON converter what to build. Spring Boot automatically applies your
     * MessageConverter bean to the listener side, so no extra config is needed.
     */
    @RabbitListener(queues = RabbitConfig.QUEUE)
    public void handle(ProvisionVmCommand command) throws InterruptedException {
        // Optimization: skip the expensive work for an obvious duplicate.
        if (processedEventRepository.existsByEventId(command.eventId())) {
            log.info("Duplicate eventId={} ignored (pre-check)", command.eventId());
            return;  // normal return => ACK => duplicate removed from the queue
        }

        simulateProvisioning(command);

        try {
            vmService.markProvisioned(command.vmId(), command.eventId());
        } catch (DataIntegrityViolationException e) {
            // Lost the race: another thread/instance claimed this eventId first.
            log.info("Duplicate eventId={} ignored (unique constraint)", command.eventId());
        } catch (BadRequestException e) {
            throw new RuntimeException(e);
        }
    }

    private void simulateProvisioning(ProvisionVmCommand command) throws InterruptedException {
        Thread.sleep(50_000); // pretend we allocate CPU, storage, NICs...
    }
}