package com.dgb.cloudbox.controller;

import com.dgb.cloudbox.dto.VmResponse;
import com.dgb.cloudbox.entity.VmStatus;
import com.dgb.cloudbox.security.AuthenticatedCustomer;
import com.dgb.cloudbox.security.VmAccessPolicy;
import com.dgb.cloudbox.service.VmService;
import com.dgb.cloudbox.util.VmPageRequests;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.constraints.Min;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PagedResourcesAssembler;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.PagedModel;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Controller to handle Virtual Machine customer specific requests like find all paginated
 *
 * @author Iara Santos
 */
@RestController
@RequestMapping("api/customers")
public class CustomerVmController {
    private final VmService vmService;
    private final VmAccessPolicy vmAccessPolicy;

    public CustomerVmController(VmService vmService, VmAccessPolicy vmAccessPolicy) {
        this.vmService = vmService;
        this.vmAccessPolicy = vmAccessPolicy;
    }

    @GetMapping("/{customerId}/vms")
    @PreAuthorize("hasAnyRole('CUSTOMER_ROLE','ADMIN_ADMIN')")
    @Operation(responses = {
            @ApiResponse(description = "Success", responseCode = "200"),
            @ApiResponse(description = "Not found", responseCode = "404"),
            @ApiResponse(description = "Bad request", responseCode = "400")
    })
    public ResponseEntity<PagedModel<EntityModel<VmResponse>>> getCustomerVirtualMachines(
            @PathVariable Long customerId,
            @RequestParam(value = "page", defaultValue = "1") @Min(1) Integer page,
            @RequestParam(value = "size", defaultValue = "20") @Min(1) Integer size,
            @RequestParam(value = "status", required = false) VmStatus status,
            @RequestParam(value = "sortBy", defaultValue = "createdAt") String sortBy,
            @RequestParam(value = "direction", defaultValue = "asc") String direction,
            @AuthenticationPrincipal AuthenticatedCustomer authenticatedCustomer,
            PagedResourcesAssembler<VmResponse> assembler
    ) {
        vmAccessPolicy.resolveCustomerId(authenticatedCustomer, customerId);

        Pageable pageable = VmPageRequests.of(page, size, sortBy, direction);
        Page<VmResponse> result = vmService.getAllVms(customerId, status, pageable);

        return ResponseEntity.ok(assembler.toModel(result));
    }
}
