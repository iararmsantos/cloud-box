package com.dgb.cloudbox.dto;

import com.dgb.cloudbox.entity.VirtualMachine;
import com.dgb.cloudbox.entity.VmStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.hateoas.RepresentationModel;
import java.time.LocalDateTime;

@Builder
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class VmResponse extends RepresentationModel<VmResponse> {
    private Long id;

    private String name;

    private Long customerId;

    private Integer cpuCores;

    private Integer memoryGb;

    private VmStatus status;

    private LocalDateTime createdAt;

    private LocalDateTime lastStatusChangedAt;

    private Long version;

    /**
     * Map Virtual Machine entity to Virtual Machine response.
     *
     * @return VmResponse object
     */
    public static VmResponse mapTo(VirtualMachine entity) {
        if (entity == null) {
            return null;
        }

        return VmResponse.builder()
                .id(entity.getId())
                .name(entity.getName())
                .customerId(entity.getCustomerId())
                .cpuCores(entity.getCpuCores())
                .memoryGb(entity.getMemoryGb())
                .status(entity.getStatus())
                .createdAt(entity.getCreatedAt())
                .lastStatusChangedAt(entity.getLastStatusChangedAt())
                .version(entity.getVersion())
                .build();
    }
}
