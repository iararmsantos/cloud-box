package com.dgb.cloudbox.objectmother;

import com.dgb.cloudbox.entity.VmAuditAction;
import com.dgb.cloudbox.entity.VmAuditEvent;
import com.dgb.cloudbox.entity.VmStatus;

/**
 * Virtual Machine Event Object Mother to handle instantiation during tests.
 *
 * @author Iara Santos
 */
public class VmAuditEventObjectMother {
    /**
     * Create a default virtual machine event with all requested vmId.
     *
     * @param vmId the id of the virtual machine the event is happening.
     *
     * @return a Virtual Machine Event
     */
    public static VmAuditEvent createDefault(Long vmId) {
        return VmAuditEvent.builder()
                .vmId(vmId)
                .action(VmAuditAction.START)
                .previousStatus(VmStatus.STOPPED)
                .newStatus(VmStatus.RUNNING)
                .actor("system")
                .build();
    }
}
