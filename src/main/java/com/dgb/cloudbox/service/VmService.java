package com.dgb.cloudbox.service;

import com.dgb.cloudbox.dto.VirtualMachineMapper;
import com.dgb.cloudbox.dto.VmRequest;
import com.dgb.cloudbox.dto.VmResponse;
import com.dgb.cloudbox.entity.VirtualMachine;
import com.dgb.cloudbox.entity.VmAuditAction;
import com.dgb.cloudbox.entity.VmAuditEvent;
import com.dgb.cloudbox.entity.VmStatus;
import com.dgb.cloudbox.exception.ResourceNotFoundException;
import com.dgb.cloudbox.repository.VmRepository;
import jakarta.transaction.Transactional;
import org.apache.coyote.BadRequestException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import java.util.UUID;

@Service
public class VmService {
    private final VmRepository vmRepository;
    private final VmAuditEventService vmAuditEventService;

    public VmService(VmRepository vmRepository, VmAuditEventService vmAuditEventService) {
        this.vmRepository = vmRepository;
        this.vmAuditEventService = vmAuditEventService;
    }

    /**
     * Create a virtual machine.
     *
     * @param request a Virtual Machine Request to be persisted.
     *
     * @return the Virtual Machine Response
     */
    public VmResponse createVm(VmRequest request) {
        VirtualMachine entity = VirtualMachineMapper.mapTo(request);

        return VmResponse.mapTo(vmRepository.save(entity));
    }

    /**
     * Get a virtual machine.
     *
     * @param id of a Virtual Machine.
     *
     * @return the Virtual Machine Response
     */
    public VmResponse getVm(Long id) throws BadRequestException {
        VirtualMachine entity = findVmOrThrow(id);

        return VmResponse.mapTo(entity);
    }

    /**
     * Get all virtual machine with a customer id and status.
     *
     * @param customerId of the Virtual Machine.
     * @param status of the Virtual Machine
     * @param pageable for pagination results to be passed to database
     *
     * @return list of Virtual Machine Responses
     */
    public Page<VmResponse> getAllVms(Long customerId, VmStatus status, Pageable pageable) {
        return vmRepository.search(customerId, status, pageable)
                .map(VmResponse::mapTo);
    }

    /**
     * Update a virtual machine.
     *
     * @param id of the Virtual Machine.
     * @param request details of Virtual Machine to be updated
     *
     * @return a Virtual Machine Responses
     */
    @Transactional
    public VmResponse updateVm(Long id, VmRequest request) throws BadRequestException {
        if (request == null) {
            throw new BadRequestException("Request cannot be null.");
        }

        VirtualMachine entity = findVmOrThrow(id);

        if (!entity.getVersion().equals(request.getVersion())) {
            throw new ObjectOptimisticLockingFailureException(VirtualMachine.class, id);
        }

        VirtualMachineMapper.updateEntity(request, entity);

        return VmResponse.mapTo(vmRepository.saveAndFlush(entity));
    }

    /**
     * Delete a virtual machine.
     *
     * @param id of a Virtual Machine.
     */
    public void deleteVm(Long id) throws BadRequestException {
        VirtualMachine entity = findVmOrThrow(id);

        vmRepository.delete(entity);
    }

    /**
     * Start a virtual machine.
     *
     * @param id of a Virtual Machine.
     *
     * @return the Virtual Machine Response started
     */
    @Transactional
    public VmResponse start(Long id) throws BadRequestException {
        String correlationId = UUID.randomUUID().toString();
        VirtualMachine entity = findVmOrThrow(id);
        VmStatus oldStatus = entity.getStatus();

        entity.start();
        vmRepository.flush();

        if (oldStatus != VmStatus.RUNNING) {
            VmAuditEvent auditEvent = VmAuditEvent.builder()
                    .vmId(entity.getId())
                    .action(VmAuditAction.START)
                    .previousStatus(oldStatus)
                    .newStatus(entity.getStatus())
                    .actor("system")
                    .correlationId(correlationId)
                    .build();

            vmAuditEventService.createEvent(auditEvent);
        }

        return VmResponse.mapTo(entity);
    }

    /**
     * Stop a virtual machine.
     *
     * @param id of a Virtual Machine.
     *
     * @return the Virtual Machine Response stopped
     */
    @Transactional
    public VmResponse stop(Long id) throws BadRequestException {
        String correlationId = UUID.randomUUID().toString();
        VirtualMachine entity = findVmOrThrow(id);
        VmStatus oldStatus = entity.getStatus();

        entity.stop();
        vmRepository.flush();

        if (oldStatus != VmStatus.STOPPED) {
            VmAuditEvent auditEvent = VmAuditEvent.builder()
                    .vmId(entity.getId())
                    .action(VmAuditAction.STOP)
                    .previousStatus(oldStatus)
                    .newStatus(entity.getStatus())
                    .actor("system")
                    .correlationId(correlationId)
                    .build();

            vmAuditEventService.createEvent(auditEvent);
        }

        return VmResponse.mapTo(entity);
    }

    /**
     * Provisioning a virtual machine.
     *
     * @param id of a Virtual Machine.
     *
     * @return the Virtual Machine Response provisioned
     */
    @Transactional
    public VmResponse markProvisioned(Long id) throws BadRequestException {
        String correlationId = UUID.randomUUID().toString();
        VirtualMachine entity = findVmOrThrow(id);
        VmStatus oldStatus = entity.getStatus();

        entity.completeProvisioning();
        vmRepository.flush();

        if (oldStatus == VmStatus.PROVISIONING) {
            VmAuditEvent auditEvent = VmAuditEvent.builder()
                    .vmId(entity.getId())
                    .action(VmAuditAction.PROVISIONING_COMPLETED)
                    .previousStatus(oldStatus)
                    .newStatus(entity.getStatus())
                    .actor("system")
                    .correlationId(correlationId)
                    .build();

            vmAuditEventService.createEvent(auditEvent);
        }

        return VmResponse.mapTo(entity);
    }

    /**
     * Find a virtual machine. or throw error if not found.
     *
     * @param id of a Virtual Machine.
     *
     * @return the Virtual Machine found
     * @throws BadRequestException if virtual machine not found.
     */
    private VirtualMachine findVmOrThrow(Long id) throws BadRequestException {
        if (id == null) {
            throw new BadRequestException("Virtual Machine id cannot be null.");
        }

        return vmRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Virtual Machine with id " + id + " not found"
                        )
                );
    }
}
