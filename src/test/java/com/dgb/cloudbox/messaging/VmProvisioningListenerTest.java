package com.dgb.cloudbox.messaging;

import com.dgb.cloudbox.repository.ProcessedEventRepository;
import com.dgb.cloudbox.service.VmService;
import org.apache.coyote.BadRequestException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VmProvisioningListenerTest {

    @Mock
    private VmService vmService;
    @Mock private ProcessedEventRepository processedEventRepository;
    @InjectMocks
    private VmProvisioningListener listener;

    // adjust the argument types to match your record
    private final ProvisionVmCommand command = new ProvisionVmCommand("abc99", 1L, 1L, 2, 4);

    @Test
    void handle_shouldMarkProvisioned_whenEventIsNew() throws Exception {
        listener.handle(command); // existsByEventId returns false by default

        verify(vmService).markProvisioned(1L, "abc99");
    }

    @Test
    void handle_shouldSkip_whenEventAlreadyProcessed() throws Exception {
        when(processedEventRepository.existsByEventId("abc99")).thenReturn(true);

        listener.handle(command);

        verifyNoInteractions(vmService);
    }

    @Test
    void handle_shouldIgnoreDuplicate_whenAnotherConsumerWinsTheRace() throws Exception {
        doThrow(new DataIntegrityViolationException("duplicate"))
                .when(vmService).markProvisioned(1L, "abc99");

        assertDoesNotThrow(() -> listener.handle(command));
    }

    @Test
    void handle_shouldWrapBadRequestException() throws Exception {
        BadRequestException cause = new BadRequestException("bad");
        doThrow(cause).when(vmService).markProvisioned(1L, "abc99");

        RuntimeException ex = assertThrows(RuntimeException.class, () -> listener.handle(command));

        assertSame(cause, ex.getCause());
    }
}