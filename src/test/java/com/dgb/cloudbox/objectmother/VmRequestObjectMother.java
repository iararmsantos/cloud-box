package com.dgb.cloudbox.objectmother;

import com.dgb.cloudbox.dto.VmRequest;
import com.dgb.cloudbox.entity.VmStatus;

/**
 * Virtual Machine Request Object Mother to handle instantiation during tests.
 *
 * @author Iara Santos
 */
public class VmRequestObjectMother {
    /**
     * Create a default virtual machine request with all values hardcoded.
     *
     * @return a Virtual Machine Request
     */
    public static VmRequest createDefault() {
        return VmRequest.builder()
                .customerId(999L)
                .name("vm-999")
                .cpuCores(8)
                .memoryGb(1)
                .status(VmStatus.PROVISIONING)
                .version(0L)
                .build();
    }
}
