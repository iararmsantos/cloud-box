package com.dgb.cloudbox.service;

import com.dgb.cloudbox.entity.VmAuditEvent;
import com.dgb.cloudbox.dto.VmAuditEventResponse;
import com.dgb.cloudbox.exception.ResourceNotFoundException;
import com.dgb.cloudbox.repository.VmAuditEventRepository;
import jakarta.validation.Valid;
import org.springframework.stereotype.Service;
import java.util.List;

@Service
public class VmAuditEventService {
    private final VmAuditEventRepository vmAuditRepository;

    public VmAuditEventService(VmAuditEventRepository vmAuditRepository) {
        this.vmAuditRepository = vmAuditRepository;
    }

    /**
     * Call repository to persist a virtual machine event.
     *
     * @param event entity to be persisted
     *
     * @return the persisted Virtual Machine Event
     */
    public VmAuditEvent createEvent(@Valid VmAuditEvent event) {
        return vmAuditRepository.save(event);
    }

    /**
     * Get all events persisted in the database.
     *
     * @return a list of persisted Virtual Machine Event
     */
    public List<VmAuditEvent> getAllEvents() {
        return vmAuditRepository.findAll();
    }

    /**
     * Find an event by its id.
     *
     * @param eventId to be searched
     *
     * @return the persisted Virtual Machine Event
     */
    public VmAuditEvent findById(Long eventId) {
        return vmAuditRepository.findById(eventId).orElseThrow(
                () ->
                        new ResourceNotFoundException(
                                "Virtual Machine with id " + eventId + " not found"
                        )
        );
    }

    /**
     * Find all events by its virtual machine id.
     *
     * @param vmId to be searched
     *
     * @return a list of Virtual Machine Event with the same virtual machine id
     */
    public List<VmAuditEventResponse> getAllEventByVmId(Long vmId) {
        return VmAuditEventResponse.mapListTo(vmAuditRepository.findAllByVmId(vmId));
    }
}
