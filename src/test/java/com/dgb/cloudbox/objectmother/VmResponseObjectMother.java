package com.dgb.cloudbox.objectmother;

import com.dgb.cloudbox.dto.VmResponse;
import com.dgb.cloudbox.entity.VmStatus;

/**
 * Virtual Machine Response Object Mother to handle instantiation during tests.
 *
 * @author Iara Santos
 */
public class VmResponseObjectMother {
    /**
     * Create a default virtual machine response with all values hardcoded.
     *
     * @return a Virtual Machine Response
     */
    public static VmResponse createDefault() {
        return VmResponse.builder()
                .id(999L)
                .customerId(999L)
                .name("vm-999")
                .cpuCores(8)
                .memoryGb(1)
                .status(VmStatus.RUNNING)
                .build();
    }

    /**
     * Create a default virtual machine request with a requested status.
     *
     * @param vmStatus the requested status
     *
     * @return a Virtual Machine Request
     */
    public static VmResponse createWithStatus(VmStatus vmStatus) {
        return VmResponse.builder()
                .id(999L)
                .customerId(999L)
                .name("vm-999")
                .cpuCores(8)
                .memoryGb(1)
                .status(vmStatus)
                .build();
    }

    /**
     * Create a default virtual machine request with custom values for id, customer id and name.
     *
     * @param number to differentiate virtual machine responses
     *
     * @return a Virtual Machine Response
     */
    public static VmResponse createDefault(Integer number) {
        return VmResponse.builder()
                .id(number.longValue())
                .customerId(number.longValue())
                .name("vm-" + number.longValue())
                .cpuCores(8)
                .memoryGb(1)
                .status(VmStatus.STOPPED)
                .build();
    }
}
