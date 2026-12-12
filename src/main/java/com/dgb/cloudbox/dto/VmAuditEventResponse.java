package com.dgb.cloudbox.dto;

import com.dgb.cloudbox.entity.VmAuditAction;
import com.dgb.cloudbox.entity.VmAuditEvent;
import com.dgb.cloudbox.entity.VmStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.Instant;
import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VmAuditEventResponse {
    private Long id;

    private Long vmId;

    private VmAuditAction action;

    private VmStatus previousStatus;

    private VmStatus newStatus;

    private Instant occurredAt;

    private String actor;

    private String correlationId;

    /**
     * Map Virtual Machine Audit Event entity to Virtual Machine Event response.
     *
     * @return Virtual Machine Event Response
     */
    public static VmAuditEventResponse mapTo(VmAuditEvent source) {
        return VmAuditEventResponse.builder()
                .id(source.getId())
                .vmId(source.getVmId())
                .action(source.getAction())
                .previousStatus(source.getPreviousStatus())
                .newStatus(source.getNewStatus())
                .actor(source.getActor())
                .occurredAt(source.getOccurredAt())
                .correlationId(source.getCorrelationId())
                .build();
    }

    /**
     * Map List of Virtual Machine Audit Event entity to List of Virtual Machine Event response.
     *
     * @return List of Virtual Machine Event Response
     */
    public static List<VmAuditEventResponse> mapListTo(List<VmAuditEvent> sources) {
        return sources.stream().map(VmAuditEventResponse::mapTo).toList();
    }
}
