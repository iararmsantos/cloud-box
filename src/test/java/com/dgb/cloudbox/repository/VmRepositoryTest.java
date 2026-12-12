package com.dgb.cloudbox.repository;

import com.dgb.cloudbox.entity.VirtualMachine;
import com.dgb.cloudbox.entity.VmStatus;
import com.dgb.cloudbox.objectmother.VirtualMachineObjectMother;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import static org.assertj.core.api.AssertionsForClassTypes.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DataJpaTest
public class VmRepositoryTest {
    @Autowired
    private VmRepository vmRepository;

    @Autowired
    private TestEntityManager entityManager;

    private Long firstId;

    @BeforeEach
    void setUp() {
        vmRepository.deleteAll();
        entityManager.flush();

        for (int i = 1; i <= 4; i++) {
            VmStatus status = (i % 2 == 0) ? VmStatus.RUNNING : VmStatus.STOPPED;
            VirtualMachine saved = entityManager.persistAndFlush(
                    VirtualMachineObjectMother.createDefault(i, status));
            if (i == 1) {
                firstId = saved.getId();
            }
        }
        entityManager.clear();
    }

    @Test
    @DisplayName("search returns all persisted Virtual Machine")
    void search_noFilters_returnsAll() {
        Page<VirtualMachine> result = vmRepository.search(null, null, PageRequest.of(0, 10));

        assertThat(result.getTotalElements()).isEqualTo(4);
        assertEquals(4, result.getContent().size());
    }

    @Test
    @DisplayName("update a virtual machine and increment version")
    void update_freshEntity_succeedsAndIncrementsVersion() {
        VirtualMachine vm = vmRepository.findById(firstId).orElseThrow();
        assertThat(vm.getVersion()).isZero();

        vm.setName("renamed");
        vmRepository.saveAndFlush(vm);
        assertThat(vm.getVersion()).isEqualTo(1L);

        vm.setCpuCores(16);
        vmRepository.saveAndFlush(vm);
        assertThat(vm.getVersion()).isEqualTo(2L);   // each successful update bumps it
    }

    @Test
    @DisplayName("update one virtual machine and lock the second")
    void update_staleEntity_throwsOptimisticLockingFailure() {
        // Two "clients" load the same row: both see version 0
        VirtualMachine first = vmRepository.findById(firstId).orElseThrow();
        // entityManager.detach is how you simulate two separate requests.
        entityManager.detach(first);
        VirtualMachine second = vmRepository.findById(firstId).orElseThrow();
        entityManager.detach(second);

        // The first client saves: version 0 -> 1
        first.setName("first-wins");
        vmRepository.saveAndFlush(first);

        // The second client still holds version 0
        second.setName("second-loses");

        assertThrows(ObjectOptimisticLockingFailureException.class,
                () -> vmRepository.saveAndFlush(second));
    }
}
