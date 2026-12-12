package com.dgb.cloudbox.repository;

import com.dgb.cloudbox.entity.VmAuditEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

/**
 * Repository for Virtual machine audit event
 *
 * @author Iara Santos
 */
public interface VmAuditEventRepository extends JpaRepository<VmAuditEvent, Long> {
    /**
     * Find all virtual machine by its id.
     *
     * @param vmId of the virtual machine.
     *
     * @return VmAuditEvent object.
     */
    List<VmAuditEvent> findAllByVmId(Long vmId);
}
