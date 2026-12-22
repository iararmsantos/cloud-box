package com.dgb.cloudbox.services;

import com.dgb.cloudbox.config.RabbitConfig;
import com.dgb.cloudbox.dto.VmRequest;
import com.dgb.cloudbox.dto.VmResponse;
import com.dgb.cloudbox.entity.VirtualMachine;
import com.dgb.cloudbox.entity.VmStatus;
import com.dgb.cloudbox.exception.InvalidStatusTransitionException;
import com.dgb.cloudbox.exception.ResourceNotFoundException;
import com.dgb.cloudbox.messaging.OutboxEvent;
import com.dgb.cloudbox.messaging.ProcessedEvent;
import com.dgb.cloudbox.messaging.ProvisionVmCommand;
import com.dgb.cloudbox.objectmother.VirtualMachineObjectMother;
import com.dgb.cloudbox.objectmother.VmRequestObjectMother;
import com.dgb.cloudbox.repository.OutboxEventRepository;
import com.dgb.cloudbox.repository.ProcessedEventRepository;
import com.dgb.cloudbox.repository.VmRepository;
import com.dgb.cloudbox.service.VmAuditEventService;
import com.dgb.cloudbox.service.VmService;
import org.apache.coyote.BadRequestException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.*;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import static org.hibernate.validator.internal.util.Contracts.assertNotNull;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class VmServiceTest {
    @Mock
    VmRepository vmRepository;

    @Mock
    VmAuditEventService vmAuditEventService;

    @Mock
    private RabbitTemplate rabbitTemplate;

    @Mock
    private OutboxEventRepository outboxEventRepository;

    @Mock
    private ProcessedEventRepository processedEventRepository;

    @InjectMocks
    private VmService vmService;

    @BeforeEach
    void setUpSynchronization() {
        TransactionSynchronizationManager.initSynchronization();
    }

    @AfterEach
    void clearSynchronization() {
        TransactionSynchronizationManager.clearSynchronization();
    }

    @Test
    @DisplayName("createVm should save a virtual machine and an outbox event")
    void createVm_shouldSaveVmWithProvisioningStatusAndMappedFields() {
        // Arrange
        Long id = 1L;
        VmRequest request = VmRequestObjectMother.createDefault();
        when(vmRepository.save(any(VirtualMachine.class)))
                .thenAnswer(invocation -> {
                    VirtualMachine vm = invocation.getArgument(0);
                    vm.setId(id);
                    return vm;
                });

        // Act
        VmResponse response = vmService.createVm(request);

        // Assert
        ArgumentCaptor<VirtualMachine> vmCaptor = ArgumentCaptor.forClass(VirtualMachine.class);
        verify(vmRepository).save(vmCaptor.capture());
        VirtualMachine savedVm = vmCaptor.getValue();

        ArgumentCaptor<OutboxEvent> eventCaptor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxEventRepository).save(eventCaptor.capture());
        OutboxEvent event = eventCaptor.getValue();

        assertAll(
                () -> assertEquals(id, response.getId()),
                () -> assertEquals(id, event.getVmId()),
                () -> assertNotNull(event.getEventId()),
                () -> assertEquals(VmStatus.PROVISIONING, savedVm.getStatus()),
                () -> assertEquals(request.getName(), savedVm.getName()),
                () -> assertEquals(request.getCpuCores(), savedVm.getCpuCores()),
                () -> assertEquals(request.getMemoryGb(), savedVm.getMemoryGb()),
                () -> assertEquals(request.getCustomerId(), savedVm.getCustomerId())
        );
        verifyNoMoreInteractions(vmRepository);
    }

    @Test
    @DisplayName("createVm should return virtual machine response")
    void createVm_shouldReturnResponseBuiltFromSavedEntity() {
        // Arrange
        VmRequest request = VmRequestObjectMother.createDefault();

        // The repository returns an entity with DB-generated values (e.g. the id),
        // which proves the response comes from the saved entity, not the request.
        VirtualMachine persisted = VirtualMachineObjectMother.createWithStatus(VmStatus.PROVISIONING);

        when(vmRepository.save(any(VirtualMachine.class))).thenReturn(persisted);

        // Act
        VmResponse result = vmService.createVm(request);

        // Assert
        assertAll(
                () -> assertNotNull(result),
                () -> assertEquals(persisted.getId(), result.getId()),
                () -> assertEquals(persisted.getStatus(), result.getStatus()),
                () -> assertEquals(persisted.getName(), result.getName())
        );
    }

    @Test
    @DisplayName("createVm should not publish when the transaction rolls back")
    void createVm_shouldNotPublish_whenRolledBack() {
        when(vmRepository.save(any(VirtualMachine.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        vmService.createVm(VmRequestObjectMother.createDefault());

        TransactionSynchronizationManager.getSynchronizations()
                .forEach(s -> s.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));

        verifyNoInteractions(rabbitTemplate);
    }

    @Test
    @DisplayName("createVm should not register a publish when save fails")
    void createVm_shouldNotRegisterPublish_whenSaveFails() {
        when(vmRepository.save(any(VirtualMachine.class)))
                .thenThrow(new DataIntegrityViolationException("save failed"));

        assertThrows(DataIntegrityViolationException.class,
                () -> vmService.createVm(VmRequestObjectMother.createDefault()));

        assertTrue(TransactionSynchronizationManager.getSynchronizations().isEmpty());
        verifyNoInteractions(rabbitTemplate);
    }

    @Test
    @DisplayName("getAllVms should return a list of virtual machine response")
    void getAllVms_shouldReturnListOfVmResponse() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 10, Sort.by(Sort.Direction.ASC, "createdAt"));

        List<VirtualMachine> vms = VirtualMachineObjectMother.mockEntityList();
        Page<VirtualMachine> vmPage = new PageImpl<>(List.of(vms.get(0), vms.get(1)), pageable, 2);

        when(vmRepository.search(null, null, pageable)).thenReturn(vmPage);

        // Act
        Page<VmResponse> result = vmService.getAllVms(null, null, pageable);

        // Assert
        verify(vmRepository).search(null, null, pageable);

        VirtualMachine first = vms.get(0);
        VirtualMachine second = vms.get(1);

        assertAll(
                () -> assertNotNull(result),
                () -> assertEquals(2, result.getContent().size()),
                () -> assertEquals(2, result.getTotalElements()),
                () -> assertEquals(0, result.getNumber()),
                () -> assertEquals(10, result.getSize()),

                () -> assertEquals(first.getName(), result.getContent().getFirst().getName()),
                () -> assertEquals(first.getCpuCores(), result.getContent().getFirst().getCpuCores()),
                () -> assertEquals(first.getStatus(), result.getContent().getFirst().getStatus()),

                () -> assertEquals(second.getName(), result.getContent().get(1).getName()),
                () -> assertEquals(second.getCpuCores(), result.getContent().get(1).getCpuCores()),
                () -> assertEquals(second.getStatus(), result.getContent().get(1).getStatus())
        );
    }

    @Test
    @DisplayName("getAllVms should return empty when no vms found")
    void getAllVms_noResults_returnsEmptyPage() {
        Pageable pageable = PageRequest.of(0, 10);
        when(vmRepository.search(null, null, pageable)).thenReturn(Page.empty(pageable));

        Page<VmResponse> result = vmService.getAllVms(null, null, pageable);

        assertTrue(result.isEmpty());
    }

    @Test
    @DisplayName("getAllVms should return filtered virtual machine when filters was requested")
    void getAllVms_withFilters_passesFiltersToRepository() {
        Pageable pageable = PageRequest.of(0, 10);
        when(vmRepository.search(5L, VmStatus.RUNNING, pageable)).thenReturn(Page.empty(pageable));

        vmService.getAllVms(5L, VmStatus.RUNNING, pageable);

        verify(vmRepository).search(5L, VmStatus.RUNNING, pageable);
    }

    @Test
    @DisplayName("getVm should return a virtual machine response")
    void getVm_shouldReturnResponse() throws BadRequestException {
        // Arrange
        VirtualMachine persisted = VirtualMachineObjectMother.createDefault();

        when(vmRepository.findById(persisted.getId()))
                .thenReturn(Optional.of(persisted));

        // Act
        VmResponse result = vmService.getVm(persisted.getId());

        // Assert
        assertAll(
                () -> assertNotNull(result),
                () -> assertEquals(persisted.getId(), result.getId()),
                () -> assertEquals(persisted.getStatus(), result.getStatus()),
                () -> assertEquals(persisted.getName(), result.getName())
        );
    }

    @Test
    @DisplayName("getVm should throw bad request when id is null")
    void getVm_shouldThrowBadRequest_whenIdIsNull() {
        // Act + Assert
        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> vmService.getVm(null));

        assertEquals("Virtual Machine id cannot be null.", ex.getMessage());
        verifyNoInteractions(vmRepository);
    }

    @Test
    @DisplayName("getVm should throw resource not found when vm does not exist")
    void getVm_shouldThrowResourceNotFound_whenVmDoesNotExist() {
        // Arrange
        Long id = 99L;
        when(vmRepository.findById(id)).thenReturn(Optional.empty());

        // Act + Assert
        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class,
                () -> vmService.getVm(id));

        assertEquals("Virtual Machine with id 99 not found", ex.getMessage());
        verify(vmRepository).findById(id);
        verify(vmRepository, never()).save(any(VirtualMachine.class));
    }

    @Test
    @DisplayName("updateVm should throw bad request when request is null")
    void updateVm_shouldThrowBadRequest_whenRequestIsNull() {
        // Act + Assert
        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> vmService.updateVm(1L, null));

        assertEquals("Request cannot be null.", ex.getMessage());
        verifyNoInteractions(vmRepository);
    }

    @Test
    @DisplayName("updateVm should throw bad request when id is null")
    void updateVm_shouldThrowBadRequest_whenIdIsNull() {
        // Arrange
        VmRequest request = VmRequestObjectMother.createDefault();

        // Act + Assert
        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> vmService.updateVm(null, request));

        assertEquals("Virtual Machine id cannot be null.", ex.getMessage());
        verifyNoInteractions(vmRepository);
    }

    @Test
    @DisplayName("updateVm should throw bad request when id and request are null")
    void updateVm_shouldCheckRequestBeforeId_whenBothAreNull() {
        // Documents the validation order
        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> vmService.updateVm(null, null));

        assertEquals("Request cannot be null.", ex.getMessage());
        verifyNoInteractions(vmRepository);
    }

    @Test
    @DisplayName("updateVm should throw resource not found when vm does not exist")
    void updateVm_shouldThrowResourceNotFound_whenVmDoesNotExist() {
        // Arrange
        Long id = 99L;
        VmRequest request = VmRequestObjectMother.createDefault();
        when(vmRepository.findById(id)).thenReturn(Optional.empty());

        // Act + Assert
        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class,
                () -> vmService.updateVm(id, request));

        assertEquals("Virtual Machine with id 99 not found", ex.getMessage());
        verify(vmRepository).findById(id);
        verify(vmRepository, never()).save(any(VirtualMachine.class));
    }

    @Test
    @DisplayName("updateVm should update existing entity and save it")
    void updateVm_shouldUpdateExistingEntityAndSaveIt() throws BadRequestException {
        // Arrange
        Long id = 1L;
        VirtualMachine existing = VirtualMachineObjectMother.createDefault();
        existing.setId(id);
        ReflectionTestUtils.setField(existing, "version", 5L);

        // A request whose values differ from the existing entity
        VmRequest request = VmRequestObjectMother.createDefault();
        request.setVersion(5L);

        when(vmRepository.findById(id)).thenReturn(Optional.of(existing));
        when(vmRepository.saveAndFlush(any(VirtualMachine.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        VmResponse result = vmService.updateVm(id, request);

        // Assert - saved entity
        ArgumentCaptor<VirtualMachine> captor = ArgumentCaptor.forClass(VirtualMachine.class);
        verify(vmRepository).saveAndFlush(captor.capture());
        VirtualMachine saved = captor.getValue();

        assertAll(
                () -> assertSame(existing, saved),
                () -> assertEquals(id, saved.getId()),
                () -> assertEquals(request.getName(), saved.getName()),
                () -> assertEquals(request.getCpuCores(), saved.getCpuCores()),
                () -> assertEquals(request.getMemoryGb(), saved.getMemoryGb())
        );

        // Assert - response
        assertAll(
                () -> assertNotNull(result),
                () -> assertEquals(id, result.getId()),
                () -> assertEquals(request.getName(), result.getName()),
                () -> assertEquals(request.getCpuCores(), saved.getCpuCores()),
                () -> assertEquals(request.getMemoryGb(), saved.getMemoryGb()),
                () -> assertEquals(request.getCustomerId(), saved.getCustomerId())
        );

        verify(vmRepository).findById(id);
        verifyNoMoreInteractions(vmRepository);
    }

    @Test
    @DisplayName("updateVm should return virtual machine response from saved entity")
    void updateVm_shouldReturnResponseBuiltFromSavedEntity() throws BadRequestException {
        // Arrange
        Long id = 1L;
        VirtualMachine existing = VirtualMachineObjectMother.createDefault();
        VmRequest request = VmRequestObjectMother.createDefault();
        existing.setVersion(request.getVersion());

        // Repository returns a different instance, proving the response
        // comes from save()'s return value and not from the entity passed in
        VirtualMachine persisted = VirtualMachineObjectMother.createDefault();

        when(vmRepository.findById(id)).thenReturn(Optional.of(existing));
        when(vmRepository.saveAndFlush(any(VirtualMachine.class))).thenReturn(persisted);

        // Act
        VmResponse result = vmService.updateVm(id, request);

        // Assert
        assertEquals(persisted.getName(), result.getName());
    }

    @Test
    @DisplayName("updateVm should lock when version is stale")
    void updateVm_staleVersion_throwsOptimisticLockingFailure() {
        // Arrange
        VirtualMachine entity = VirtualMachineObjectMother.createDefault(1, VmStatus.RUNNING);
        ReflectionTestUtils.setField(entity, "version", 5L);

        // Act
        when(vmRepository.findById(1L)).thenReturn(Optional.of(entity));

        VmRequest request = VmRequestObjectMother.createDefault();
        request.setVersion(3L);   // client saw an old version

        // Assert
        assertThrows(ObjectOptimisticLockingFailureException.class,
                () -> vmService.updateVm(1L, request));

        verify(vmRepository, never()).save(any());
    }

    @Test
    @DisplayName("updateVm should succeed when version is matching")
    void updateVm_matchingVersion_succeeds() {
        // Arrange
        VirtualMachine entity = VirtualMachineObjectMother.createDefault(1, VmStatus.RUNNING);
        ReflectionTestUtils.setField(entity, "version", 5L);

        // Act
        when(vmRepository.findById(1L)).thenReturn(Optional.of(entity));
        when(vmRepository.saveAndFlush(any(VirtualMachine.class))).thenReturn(entity);

        VmRequest request = VmRequestObjectMother.createDefault();
        request.setVersion(5L);

        // Assert
        assertDoesNotThrow(() -> vmService.updateVm(1L, request));
    }

    @Test
    @DisplayName("deleteVm should delete vm when it exist")
    void deleteVm_shouldDeleteVm_WhenVmExists() throws BadRequestException {
        // Arrange
        Long vmId = 999L;
        VirtualMachine virtualMachine = VirtualMachineObjectMother.createDefault();

        when(vmRepository.findById(vmId))
                .thenReturn(Optional.of(virtualMachine));

        // Act
        vmService.deleteVm(vmId);

        // Assert
        verify(vmRepository).findById(virtualMachine.getId());
        verify(vmRepository).delete(virtualMachine);
    }

    @Test
    @DisplayName("deleteVm should throw bad request when id is null")
    void deleteVm_shouldThrowBadRequest_whenIdIsNull() {
        // Act + Assert
        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> vmService.deleteVm(null));

        assertEquals("Virtual Machine id cannot be null.", ex.getMessage());
        verifyNoInteractions(vmRepository);
    }

    @Test
    @DisplayName("deleteVm should throw resource not found when vm does not exist")
    void deleteVm_shouldThrowResourceNotFound_whenVmDoesNotExist() {
        // Arrange
        Long id = 99L;
        when(vmRepository.findById(id)).thenReturn(Optional.empty());

        // Act + Assert
        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class,
                () -> vmService.deleteVm(id));

        assertEquals("Virtual Machine with id 99 not found", ex.getMessage());
        verify(vmRepository).findById(id);
        verify(vmRepository, never()).save(any(VirtualMachine.class));
    }

    @Test
    @DisplayName("start should update status from stopped to running")
    void start_shouldUpdateStatusToRunning_WhenStatusStopped() throws BadRequestException {
        // Arrange
        Long id = 1L;
        VirtualMachine vm = VirtualMachineObjectMother.createWithStatus(VmStatus.STOPPED);
        vm.setId(id);

        when(vmRepository.findById(id)).thenReturn(Optional.of(vm));

        // Act
        VmResponse result = vmService.start(id);

        // Assert
        assertEquals(VmStatus.RUNNING, vm.getStatus());
        assertEquals(VmStatus.RUNNING, result.getStatus());
        assertEquals(id, result.getId());
    }

    @Test
    @DisplayName("start should throw resource not found when vm does not exist")
    void start_shouldThrowResourceNotFound_whenVmDoesNotExist() {
        // Arrange
        Long id = 99L;
        when(vmRepository.findById(id)).thenReturn(Optional.empty());

        // Act + Assert
        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class,
                () -> vmService.start(id));

        assertEquals("Virtual Machine with id 99 not found", ex.getMessage());
        verify(vmRepository).findById(id);
        verify(vmRepository, never()).save(any(VirtualMachine.class));
    }

    @Test
    @DisplayName("start should not update status when it is already running")
    void start_shouldReturnRunningResponseWithoutChanges_whenAlreadyRunning() throws BadRequestException {
        // Arrange
        Long id = 1L;
        VirtualMachine vm = VirtualMachineObjectMother.createWithStatus(VmStatus.RUNNING);
        vm.setId(id);
        LocalDateTime timestampBefore = vm.getLastStatusChangedAt();
        when(vmRepository.findById(id)).thenReturn(Optional.of(vm));

        // Act
        VmResponse result = vmService.start(id);

        // Assert
        assertEquals(VmStatus.RUNNING, result.getStatus());
        assertEquals(timestampBefore, vm.getLastStatusChangedAt());
    }

    @Test
    @DisplayName("start should propagate invalid transition when status is provisioning")
    void start_shouldPropagateInvalidTransition_whenProvisioning() {
        // Arrange
        Long id = 1L;
        VirtualMachine vm = VirtualMachineObjectMother.createWithStatus(VmStatus.PROVISIONING);
        vm.setId(id);
        when(vmRepository.findById(id)).thenReturn(Optional.of(vm));

        // Act + Assert
        assertThrows(InvalidStatusTransitionException.class, () -> vmService.start(id));
        assertEquals(VmStatus.PROVISIONING, vm.getStatus());
    }

    @Test
    @DisplayName("stop should update status from running to stopped")
    void stop_shouldUpdateStatusToStopped_WhenStatusRunning() throws BadRequestException {
        // Arrange
        Long id = 1L;
        VirtualMachine vm = VirtualMachineObjectMother.createWithStatus(VmStatus.RUNNING);
        vm.setId(id);
        when(vmRepository.findById(id)).thenReturn(Optional.of(vm));

        // Act
        VmResponse result = vmService.stop(id);

        // Assert
        assertEquals(VmStatus.STOPPED, vm.getStatus());
        assertEquals(VmStatus.STOPPED, result.getStatus());
        assertEquals(id, result.getId());
    }

    @Test
    @DisplayName("stop should throw resource not found when vm does not exist")
    void stop_shouldThrowResourceNotFound_whenVmDoesNotExist() {
        // Arrange
        Long id = 99L;
        when(vmRepository.findById(id)).thenReturn(Optional.empty());

        // Act + Assert
        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class,
                () -> vmService.stop(id));

        assertEquals("Virtual Machine with id 99 not found", ex.getMessage());
        verify(vmRepository).findById(id);
        verify(vmRepository, never()).save(any(VirtualMachine.class));
    }

    @Test
    @DisplayName("stop should not update status when already stopped")
    void stop_shouldReturnStoppedResponseWithoutChanges_whenAlreadyStopped() throws BadRequestException {
        // Arrange
        Long id = 1L;
        VirtualMachine vm = VirtualMachineObjectMother.createWithStatus(VmStatus.STOPPED);
        vm.setId(id);
        LocalDateTime timestampBefore = vm.getLastStatusChangedAt();
        when(vmRepository.findById(id)).thenReturn(Optional.of(vm));

        // Act
        VmResponse result = vmService.stop(id);

        // Assert
        assertEquals(VmStatus.STOPPED, result.getStatus());
        assertEquals(timestampBefore, vm.getLastStatusChangedAt());
    }

    @Test
    @DisplayName("provisioned should update status from provisioning to stopped")
    void markProvisioned_shouldUpdateStatusToStopped() throws BadRequestException {
        // Arrange
        Long id = 1L;
        String eventId = "abc99";
        VirtualMachine vm = VirtualMachineObjectMother.createWithStatus(VmStatus.PROVISIONING);
        vm.setId(id);
        when(vmRepository.findById(id)).thenReturn(Optional.of(vm));

        // Act
        VmResponse result = vmService.markProvisioned(id, eventId);

        // Assert
        assertEquals(VmStatus.STOPPED, vm.getStatus());
        assertEquals(VmStatus.STOPPED, result.getStatus());
        assertEquals(id, result.getId());
    }

    @Test
    @DisplayName("markProvisioned should throw resource not found when vm does not exist")
    void markProvisioned_shouldThrowResourceNotFound_whenVmDoesNotExist() {
        // Arrange
        Long id = 99L;
        String eventId = "abc99";
        when(vmRepository.findById(id)).thenReturn(Optional.empty());

        // Act + Assert
        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class,
                () -> vmService.markProvisioned(id, eventId));

        assertEquals("Virtual Machine with id 99 not found", ex.getMessage());
        verify(vmRepository).findById(id);
        verify(vmRepository, never()).save(any(VirtualMachine.class));
    }

    @Test
    @DisplayName("markProvisioned should propagate invalid transition when status is running")
    void markProvisioned_shouldPropagateInvalidTransition_whenRunning() {
        // Arrange
        Long id = 1L;
        String eventId = "abc99";
        VirtualMachine vm = VirtualMachineObjectMother.createWithStatus(VmStatus.RUNNING);
        vm.setId(id);
        when(vmRepository.findById(id)).thenReturn(Optional.of(vm));

        // Act + Assert
        assertThrows(InvalidStatusTransitionException.class, () -> vmService.markProvisioned(id, eventId));
        assertEquals(VmStatus.RUNNING, vm.getStatus());
    }

    @Test
    @DisplayName("markProvisioned should stop before any change when the event is a duplicate")
    void markProvisioned_shouldNotChangeVm_whenEventIsDuplicate() {
        VirtualMachine vm = VirtualMachineObjectMother.createWithStatus(VmStatus.PROVISIONING);
        when(vmRepository.findById(1L)).thenReturn(Optional.of(vm));
        when(processedEventRepository.saveAndFlush(any(ProcessedEvent.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate event"));

        assertThrows(DataIntegrityViolationException.class,
                () -> vmService.markProvisioned(1L, "abc99"));

        assertEquals(VmStatus.PROVISIONING, vm.getStatus());
        verify(vmRepository, never()).flush();
        verifyNoInteractions(vmAuditEventService);
    }
}
