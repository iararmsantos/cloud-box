package com.dgb.cloudbox.messaging;

import com.dgb.cloudbox.config.RabbitConfig;
import com.dgb.cloudbox.entity.VmStatus;
import com.dgb.cloudbox.objectmother.VirtualMachineObjectMother;
import com.dgb.cloudbox.repository.OutboxEventRepository;
import com.dgb.cloudbox.repository.VmRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.ReturnedMessage;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import java.util.List;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OutboxPublisherTest {

    @Mock
    private OutboxEventRepository outboxEventRepository;
    @Mock
    private VmRepository vmRepository;
    @Mock
    private RabbitTemplate rabbitTemplate;
    @InjectMocks
    private OutboxPublisher publisher;

    private final OutboxEvent event = new OutboxEvent("abc99", 1L);

    @BeforeEach
    void setUp() {
        when(outboxEventRepository
                .findTop50ByPublishedAtIsNullAndRetryCountLessThanOrderById(anyInt()))
                .thenReturn(List.of(event));
        when(vmRepository.findById(1L)).thenReturn(Optional.of(
                VirtualMachineObjectMother.createWithStatus(VmStatus.PROVISIONING)));
    }

    @Test
    void publishPending_shouldMarkPublished_whenBrokerAcks() {
        doAnswer(invocation -> {
            CorrelationData correlation = invocation.getArgument(3);
            correlation.getFuture().complete(new CorrelationData.Confirm(true, null));
            return null;
        }).when(rabbitTemplate).convertAndSend(eq(RabbitConfig.EXCHANGE),
                eq(RabbitConfig.ROUTING_KEY), any(ProvisionVmCommand.class),
                any(CorrelationData.class));

        publisher.publishPending();

        assertNotNull(event.getPublishedAt());
        assertEquals(0, event.getRetryCount());
        verify(outboxEventRepository).save(event);
    }

    @Test
    void publishPending_shouldIncrementRetryCount_whenSendFails() {
        doThrow(new AmqpException("broker down"))
                .when(rabbitTemplate).convertAndSend(eq(RabbitConfig.EXCHANGE),
                        eq(RabbitConfig.ROUTING_KEY), any(ProvisionVmCommand.class),
                        any(CorrelationData.class));

        publisher.publishPending();

        assertNull(event.getPublishedAt());
        assertEquals(1, event.getRetryCount());
        verify(outboxEventRepository).save(event);
    }

    @Test
    void publishPending_shouldIncrementRetryCount_whenBrokerNacks() {
        doAnswer(invocation -> {
            CorrelationData correlation = invocation.getArgument(3);
            correlation.getFuture().complete(new CorrelationData.Confirm(false, "rejected"));
            return null;
        }).when(rabbitTemplate).convertAndSend(anyString(), anyString(),
                any(Object.class), any(CorrelationData.class));

        publisher.publishPending();

        assertEquals(1, event.getRetryCount());
        assertNull(event.getPublishedAt());
    }

    @Test
    void publishPending_shouldIncrementRetryCount_whenMessageIsReturned() {
        doAnswer(invocation -> {
            CorrelationData correlation = invocation.getArgument(3);
            correlation.setReturned(new ReturnedMessage(new Message(new byte[0]),
                    312, "NO_ROUTE", RabbitConfig.EXCHANGE, RabbitConfig.ROUTING_KEY));
            correlation.getFuture().complete(new CorrelationData.Confirm(true, null));
            return null;
        }).when(rabbitTemplate).convertAndSend(anyString(), anyString(),
                any(Object.class), any(CorrelationData.class));

        publisher.publishPending();

        assertEquals(1, event.getRetryCount());
        assertNull(event.getPublishedAt());
    }
}
