package com.dgb.cloudbox.objectmother;

import com.dgb.cloudbox.entity.VirtualMachine;
import com.dgb.cloudbox.entity.VmStatus;
import java.util.ArrayList;
import java.util.List;

/**
 * Virtual Machine Object Mother to handle instantiation during tests.
 *
 * @author Iara Santos
 */
public class VirtualMachineObjectMother {
    /**
     * Create a default virtual machine with all values hardcoded.
     *
     * @return a Virtual Machine
     */
    public static VirtualMachine createDefault() {
        return VirtualMachine.builder()
                .id(999L)
                .customerId(999L)
                .name("vm-999")
                .cpuCores(8)
                .memoryGb(1)
                .status(VmStatus.RUNNING)
                .build();
    }

    /**
     * Create a default virtual machine with id, customer id and name based in the parameter.
     *
     * @param number a number to differentiate one instance of another
     *
     * @return a Virtual Machine
     */
    public static VirtualMachine createDefault(Integer number) {
        return VirtualMachine.builder()
                .id(number.longValue())
                .customerId(number.longValue())
                .name("vm-" + number.longValue())
                .cpuCores(8)
                .memoryGb(1)
                .status(VmStatus.STOPPED)
                .build();
    }

    /**
     * Create a default virtual machine with requested number and status.
     *
     * @param number to differentiate one vm of another regarding
     *               customer id and name
     * @param status the requested status of the vm
     * @return a Virtual Machine
     */
    public static VirtualMachine createDefault(Integer number, VmStatus status) {
        return VirtualMachine.builder()
                .customerId(number.longValue())
                .name("vm-" + number.longValue())
                .cpuCores(8)
                .memoryGb(1)
                .status(status)
                .build();
    }

    /**
     * Create a default virtual machine with requested status.
     *
     * @param vmStatus the requested status of the vm
     *
     * @return a Virtual Machine
     */
    public static VirtualMachine createWithStatus(VmStatus vmStatus) {
        return VirtualMachine.builder()
                .id(999L)
                .customerId(999L)
                .name("vm-999")
                .cpuCores(8)
                .memoryGb(1)
                .status(vmStatus)
                .build();
    }

    /**
     * Create a default list of virtual machine with hardcoded values.
     *
     * @return a list of Virtual Machines
     */
    public static List<VirtualMachine> mockEntityList() {
        List<VirtualMachine> vms = new ArrayList<>();
        for (int i = 0; i <= 14; i++) {
            vms.add(createDefault(i));
        }

        return vms;
    }
}
