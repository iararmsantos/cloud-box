package com.dgb.cloudbox.messaging;

public record ProvisionVmCommand(String eventId, Long vmId, Long customerId,
                                 int cpuCores, int memoryGb) {}
