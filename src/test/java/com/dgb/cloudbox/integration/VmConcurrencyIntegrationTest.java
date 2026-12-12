package com.dgb.cloudbox.integration;

import com.dgb.cloudbox.dto.VmRequest;
import com.dgb.cloudbox.dto.VmResponse;
import com.dgb.cloudbox.entity.VirtualMachine;
import com.dgb.cloudbox.entity.VmStatus;
import com.dgb.cloudbox.objectmother.VirtualMachineObjectMother;
import com.dgb.cloudbox.objectmother.VmRequestObjectMother;
import com.dgb.cloudbox.repository.VmRepository;
import com.dgb.cloudbox.service.VmService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest
public class VmConcurrencyIntegrationTest {
    @Autowired
    private VmRepository vmRepository;

    @Autowired
    private VmService vmService;

    @Autowired
    private PlatformTransactionManager txManager;

    private Long id;

    @BeforeEach
    void setUp() {
        VirtualMachine saved = vmRepository.saveAndFlush(
                VirtualMachineObjectMother.createDefault(1, VmStatus.RUNNING));
        id = saved.getId();
        System.out.println("after setUp, db version = "
                + vmRepository.findById(id).orElseThrow().getVersion());
    }

    @AfterEach
    void cleanUp() {
        vmRepository.deleteById(id);   // nothing is rolled back in this test
    }

    @Test
    @DisplayName("twoConcurrentUpdates one succeed and another get lock")
    public void twoConcurrentUpdates_oneSucceeds_otherGetsOptimisticLockFailure() throws Exception {
        TransactionTemplate tx = new TransactionTemplate(txManager);
        // The latch forces the overlap. Without it, one thread could finish before the other starts, and nothing would conflict.
        CountDownLatch bothHaveRead = new CountDownLatch(2);
        ExecutorService pool = Executors.newFixedThreadPool(2);

        Callable<Throwable> updateA = () -> update(tx, bothHaveRead, "name-a");
        Callable<Throwable> updateB = () -> update(tx, bothHaveRead, "name-b");

        List<Future<Throwable>> results = pool.invokeAll(List.of(updateA, updateB));
        pool.shutdown();

        List<Throwable> failures = new ArrayList<>();
        for (Future<Throwable> f : results) {
            Throwable t = f.get();
            if (t != null) failures.add(t);
        }

        assertThat(failures).hasSize(1);
        assertThat(failures.getFirst()).isInstanceOf(ObjectOptimisticLockingFailureException.class);

        VirtualMachine stored = vmRepository.findById(id).orElseThrow();
        assertThat(stored.getVersion()).isEqualTo(1L);          // only one write landed
        assertThat(stored.getName()).isIn("name-a", "name-b");  // and it is intact
    }

    @Test
    @DisplayName("updateVm should reject second update to the same virtaul machine")
    void updateVm_secondUpdateWithOldVersion_isRejected() throws Exception {
        VmRequest request = VmRequestObjectMother.createDefault();
        request.setVersion(0L);

        VmResponse updated = vmService.updateVm(id, request);   // version 0 -> 1

        // same payload again, still claiming version 0
        assertThrows(ObjectOptimisticLockingFailureException.class,
                () -> vmService.updateVm(id, request));
    }

    @Test
    @DisplayName("updateVm should use version of previous response")
    void updateVm_usingVersionFromPreviousResponse_succeeds() throws Exception {
        VmRequest request = VmRequestObjectMother.createDefault();
        request.setVersion(0L);

        VmResponse first = vmService.updateVm(id, request);

        request.setVersion(first.getVersion());
        request.setName("Test Update");
        VmResponse second = vmService.updateVm(id, request);

        assertThat(second.getVersion()).isEqualTo(2L);
    }

    /**
     * Updates a {@link VirtualMachine} name inside a transaction while coordinating
     * two threads so both read the initial entity state before either commits.
     *
     * @param tx           transaction template used to run the update transaction
     * @param bothHaveRead latch signaling that both threads have read the entity
     *                     and waiting for the peer thread before applying changes
     * @param newName      new name to assign to the virtual machine before commit
     * @return the thrown {@link Throwable} if the transaction fails, or {@code null}
     *         if it completes without error
     */
    private Throwable update(TransactionTemplate tx, CountDownLatch bothHaveRead, String newName) {
        try {
            tx.executeWithoutResult(status -> {
                VirtualMachine vm = vmRepository.findById(id).orElseThrow();  // both read version 0
                bothHaveRead.countDown();
                try {
                    bothHaveRead.await(5, TimeUnit.SECONDS);                  // wait for the other thread
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                vm.setName(newName);   // dirty-checked and flushed at commit
            });
            return null;
        } catch (Throwable t) {
            return t;
        }
    }
}
