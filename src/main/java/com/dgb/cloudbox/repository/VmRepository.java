package com.dgb.cloudbox.repository;

import com.dgb.cloudbox.entity.VirtualMachine;
import com.dgb.cloudbox.entity.VmStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

/**
 * Repository for Virtual Machine entity.
 *
 * @author Iara Santos
 */
@Repository
public interface VmRepository extends JpaRepository<VirtualMachine, Long> {

    /**
     * Find all virtual machine with the same customer id and
     * status.
     *
     * @param customerId the owner of the virtual machine.
     * @param status of the virtual machine.
     *
     * @return Virtual Machine entity.
     */
    @Query("""
    SELECT v FROM VirtualMachine v
    WHERE (:status IS NULL OR v.status = :status)
      AND (:customerId IS NULL OR v.customerId = :customerId)
""")
    Page<VirtualMachine> search(@Param("customerId") Long customerId,
                    @Param("status") VmStatus status,
                    Pageable pageable);
}
