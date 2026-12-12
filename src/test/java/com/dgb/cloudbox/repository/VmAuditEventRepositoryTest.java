package com.dgb.cloudbox.repository;

import com.dgb.cloudbox.entity.VmAuditAction;
import com.dgb.cloudbox.entity.VmAuditEvent;
import com.dgb.cloudbox.entity.VmStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import java.time.Instant;
import java.util.List;
import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
public class VmAuditEventRepositoryTest {
    private static final Instant T0 = Instant.parse("2024-01-01T10:00:00Z");

    @Autowired
    private VmAuditEventRepository auditRepository;

    @Autowired
    private TestEntityManager entityManager;

    @Test
    @DisplayName("findAllByVmId returns only events belonging to the given VM")
    void findAllByVmId_returnsOnlyMatchingVm() {
        VmAuditEvent a1 = persist(1L, T0);
        VmAuditEvent a2 = persist(1L, T0.plusSeconds(10));
        persist(2L, T0.plusSeconds(5));

        List<VmAuditEvent> result = auditRepository.findAllByVmId(1L);

        assertThat(result)
                .extracting(VmAuditEvent::getId)
                .containsExactlyInAnyOrder(a1.getId(), a2.getId());
        assertThat(result).allMatch(e -> e.getVmId().equals(1L));
    }

    @Test
    @DisplayName("findAllByVmId returns an empty list when the VM has no events")
    void findAllByVmId_unknownVm_returnsEmpty() {
        persist(1L, T0);

        assertThat(auditRepository.findAllByVmId(999L)).isEmpty();
    }

    /**
     * Persists and flushes an event, then clears the persistence context so
     *
     * <p>subsequent repository calls hit the database rather than the 1st-level cache.</p>
     *
     */
    private VmAuditEvent persist(Long vmId, Instant occurredAt) {
        VmAuditEvent event = new VmAuditEvent();
        event.setVmId(vmId);
        event.setAction(VmAuditAction.START);
        event.setActor("test-user");
        event.setPreviousStatus(VmStatus.STOPPED);
        event.setNewStatus(VmStatus.RUNNING);
        event.setCorrelationId("1");

        VmAuditEvent saved = entityManager.persistFlushFind(event);

        entityManager.getEntityManager()
                .createNativeQuery("UPDATE vm_audit_event SET occurred_at = ?1 WHERE id = ?2")
                .setParameter(1, occurredAt)
                .setParameter(2, saved.getId())
                .executeUpdate();

        entityManager.clear(); // evict the stale entity so queries reload from the DB
        return saved;
    }
}
