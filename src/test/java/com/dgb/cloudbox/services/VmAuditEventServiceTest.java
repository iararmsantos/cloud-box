package com.dgb.cloudbox.services;

import com.dgb.cloudbox.dto.VmAuditEventResponse;
import com.dgb.cloudbox.entity.VmAuditEvent;
import com.dgb.cloudbox.exception.ResourceNotFoundException;
import com.dgb.cloudbox.objectmother.VmAuditEventObjectMother;
import com.dgb.cloudbox.repository.VmAuditEventRepository;
import com.dgb.cloudbox.service.VmAuditEventService;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import java.util.List;
import java.util.Optional;
import static org.hibernate.validator.internal.util.Contracts.assertNotNull;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class VmAuditEventServiceTest {
    @Mock
    VmAuditEventRepository vmAuditRepository;

    @InjectMocks
    VmAuditEventService vmAuditEventService;

    // ---------- createEvent ----------

    @Test
    @DisplayName("createEvent should save event and return event entity")
    void createEvent_shouldSaveAndReturnEvent() {
        // Arrange
        VmAuditEvent event = VmAuditEventObjectMother.createDefault(1L);
        when(vmAuditRepository.save(event)).thenReturn(event);

        // Act
        VmAuditEvent result = vmAuditEventService.createEvent(event);

        // Assert
        assertSame(event, result);
        verify(vmAuditRepository).save(event);
        verifyNoMoreInteractions(vmAuditRepository);
    }

    // ---------- getAllEvents ----------

    @Test
    @DisplayName("getAllEvents should return all persisted events")
    void getAllEvents_shouldReturnHistoryFromRepository() {
        // Arrange
        Long vmId = 1L;
        List<VmAuditEvent> history = List.of(VmAuditEventObjectMother.createDefault(vmId),
                VmAuditEventObjectMother.createDefault(vmId));
        when(vmAuditRepository.findAll()).thenReturn(history);

        // Act
        List<VmAuditEvent> result = vmAuditEventService.getAllEvents();

        // Assert
        assertEquals(2, result.size());
        assertSame(history, result);
        verify(vmAuditRepository).findAll();
    }

    @Test
    @DisplayName("getAllEvents should return empty when no persisted events")
    void getAllEvents_shouldReturnEmptyList_WhenNoHistory() {
        // Arrange
        when(vmAuditRepository.findAll()).thenReturn(List.of());

        // Act
        List<VmAuditEvent> result = vmAuditEventService.getAllEvents();

        // Assert
        assertTrue(result.isEmpty());
    }

    // ---------- findById ----------

    @Test
    @DisplayName("findById should return found event")
    void findById_shouldReturnEvent_WhenExists() {
        // Arrange
        Long eventId = 10L;
        VmAuditEvent event = VmAuditEventObjectMother.createDefault(1L);
        when(vmAuditRepository.findById(eventId)).thenReturn(Optional.of(event));

        // Act
        VmAuditEvent result = vmAuditEventService.findById(eventId);

        // Assert
        assertSame(event, result);
        verify(vmAuditRepository).findById(eventId);
    }

    @Test
    @DisplayName("findById should throw resource not found when event not found")
    void findById_shouldThrowResourceNotFound_WhenMissing() {
        // Arrange
        Long eventId = 99L;
        when(vmAuditRepository.findById(eventId)).thenReturn(Optional.empty());

        // Act
        ResourceNotFoundException ex = assertThrows(
                ResourceNotFoundException.class,
                () -> vmAuditEventService.findById(eventId)
        );

        // Assert
        assertTrue(ex.getMessage().contains("99"));
        verify(vmAuditRepository).findById(eventId);
    }

    // ---------- getAllEventByVmId ----------

    @Test
    @DisplayName("getAllEventByVmId should return found event with the requested vm id")
    void getAllEventByVmId_shouldReturnEventsFromRepository() {
        // Arrange
        Long vmId = 1L;
        List<VmAuditEvent> persisted = List.of(VmAuditEventObjectMother.createDefault(vmId));

        when(vmAuditRepository.findAllByVmId(vmId)).thenReturn(persisted);

        // Act
        List<VmAuditEventResponse> result = vmAuditEventService.getAllEventByVmId(vmId);

        // Assert
        assertAll(
                () -> assertNotNull(result),
                () -> Assertions.assertEquals(persisted.getFirst().getId(), result.getFirst().getId()),
                () -> Assertions.assertEquals(persisted.getFirst().getNewStatus(), result.getFirst().getNewStatus()),
                () -> Assertions.assertEquals(persisted.getFirst().getVmId(), result.getFirst().getVmId())
        );
        verify(vmAuditRepository).findAllByVmId(vmId);
    }

    @Test
    @DisplayName("getAllEventByVmId should return empty list when no events found")
    void getAllEventByVmId_shouldReturnEmptyList_WhenNoEvents() {
        // Arrange
        Long vmId = 2L;
        when(vmAuditRepository.findAllByVmId(vmId)).thenReturn(List.of());

        // Act
        List<VmAuditEventResponse> result = vmAuditEventService.getAllEventByVmId(vmId);

        // Assert
        assertTrue(result.isEmpty());
    }
}
