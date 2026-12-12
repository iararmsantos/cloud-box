package com.dgb.cloudbox.dto;

import com.dgb.cloudbox.entity.VirtualMachine;
import java.time.LocalDateTime;

/**
 * Virtual Machine Mapper responsible to map Requests, Responses, and Update Requests
 *
 * <p>To Virtual Machine Entity.</p>
 *
 * @author Iara Santos
 */
public class VirtualMachineMapper {
    /**
     * Map Virtual Machine Request to Virtual Machine entity.
     *
     * @return Virtual Machine entity
     */
    public static VirtualMachine mapTo(VmRequest request) {
        if (request == null) {
            return null;
        }

        return VirtualMachine.builder()
                .name(request.getName())
                .customerId(request.getCustomerId())
                .cpuCores(request.getCpuCores())
                .memoryGb(request.getMemoryGb())
                .build();
    }

    /**
     * Map Virtual Machine Response to Virtual Machine entity.
     *
     * @return Virtual Machine entity
     */
    public static VirtualMachine mapTo(VmResponse response) {
        if (response == null) {
            return null;
        }
        return VirtualMachine.builder()
                .id(response.getId())
                .name(response.getName())
                .customerId(response.getCustomerId())
                .cpuCores(response.getCpuCores())
                .memoryGb(response.getMemoryGb())
                .createdAt(response.getCreatedAt())
                .status(response.getStatus())
                .build();
    }

    /**
     * Map Virtual Machine Request to Virtual Machine entity target.
     */
    public static void updateEntity(VmRequest request, VirtualMachine target) {
        target.setCpuCores(request.getCpuCores());
        target.setCustomerId(request.getCustomerId());
        target.setMemoryGb(request.getMemoryGb());
        target.setName(request.getName());
        target.setLastStatusChangedAt(LocalDateTime.now());
    }
}
