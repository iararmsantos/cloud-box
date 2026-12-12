package com.dgb.cloudbox.controller;

import com.dgb.cloudbox.dto.VmAuditEventResponse;
import com.dgb.cloudbox.dto.VmRequest;
import com.dgb.cloudbox.dto.VmResponse;
import com.dgb.cloudbox.entity.VmStatus;
import com.dgb.cloudbox.security.AuthenticatedCustomer;
import com.dgb.cloudbox.security.VmAccessPolicy;
import com.dgb.cloudbox.service.VmAuditEventService;
import com.dgb.cloudbox.service.VmService;
import com.dgb.cloudbox.util.VmPageRequests;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import org.apache.coyote.BadRequestException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PagedResourcesAssembler;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.PagedModel;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import java.util.List;

/**
 * Controller to handle Virtual Machine requests like create, update, find by id, find all, delete
 * start, top, and  provisioning
 *
 * @author Iara Santos
 */
@RestController
@RequestMapping("api/vms")
@Validated
public class VmController {
    private final VmService vmService;
    private final VmAccessPolicy vmAccessPolicy;
    private final VmAuditEventService vmAuditEventService;

    public VmController(VmService vmService, VmAccessPolicy vmAccessPolicy, VmAuditEventService vmAuditEventService) {
        this.vmService = vmService;
        this.vmAccessPolicy = vmAccessPolicy;
        this.vmAuditEventService = vmAuditEventService;
    }



    @PostMapping
    @Operation(responses = {
            @ApiResponse(description = "Success", responseCode = "201"),
            @ApiResponse(description = "Not found", responseCode = "404")
    })
    public ResponseEntity<VmResponse> createVirtualMachine(
            @Valid @RequestBody VmRequest request) {

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(vmService.createVm(request));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('CUSTOMER_ROLE','ADMIN_ADMIN')")
    @Operation(responses = {
            @ApiResponse(description = "Success", responseCode = "200"),
            @ApiResponse(description = "Not found", responseCode = "404"),
            @ApiResponse(description = "Bad request", responseCode = "400")
    })
    public ResponseEntity<PagedModel<EntityModel<VmResponse>>> getAllVirtualMachines(
            @RequestParam(value = "page", defaultValue = "1") @Min(1) Integer page,
            @RequestParam(value = "size", defaultValue = "20") @Min(1) Integer size,
            @RequestParam(value = "status", required = false) VmStatus status,
            @RequestParam(value = "customerId", required = false) Long customerId,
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

    @GetMapping("/{id}")
    @Operation(responses = {
            @ApiResponse(description = "Success", responseCode = "200"),
            @ApiResponse(description = "Not found", responseCode = "404"),
            @ApiResponse(description = "Bad request", responseCode = "400")
    })
    public ResponseEntity<VmResponse> getVirtualMachine(@PathVariable("id") Long id) throws BadRequestException {

        return ResponseEntity.status(HttpStatus.OK)
                .body(vmService.getVm(id));
    }

    @PutMapping("/{id}")
    @Operation(responses = {
            @ApiResponse(description = "Success", responseCode = "200"),
            @ApiResponse(description = "Not found", responseCode = "404"),
            @ApiResponse(description = "Bad request", responseCode = "400")
    })
    public ResponseEntity<VmResponse> updateVirtualMachine(@PathVariable("id") Long id,
                                                           @Valid @RequestBody VmRequest request) throws BadRequestException {
        return ResponseEntity.status(HttpStatus.OK)
                .body(vmService.updateVm(id, request));
    }

    @DeleteMapping("/{id}")
    @Operation(responses = {
            @ApiResponse(description = "Success", responseCode = "204"),
            @ApiResponse(description = "Not found", responseCode = "404"),
            @ApiResponse(description = "Bad request", responseCode = "400")
    })
    public ResponseEntity<Void> deleteVirtualMachine(
            @PathVariable Long id) throws BadRequestException {

        vmService.deleteVm(id);

        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/start")
    @Operation(responses = {
            @ApiResponse(responseCode = "200", description = "VM started"),
            @ApiResponse(responseCode = "404", description = "VM not found"),
            @ApiResponse(responseCode = "409", description = "VM cannot be started in its current state")
    })
    public ResponseEntity<VmResponse> start(@PathVariable Long id) throws BadRequestException {
        return ResponseEntity.status(HttpStatus.OK)
                .body(vmService.start(id));
    }

    @PostMapping("/{id}/stop")
    @Operation(responses = {
            @ApiResponse(responseCode = "200", description = "VM stopped"),
            @ApiResponse(responseCode = "404", description = "VM not found"),
            @ApiResponse(responseCode = "409", description = "VM cannot be stopped in its current state")
    })
    public ResponseEntity<VmResponse> stop(@PathVariable Long id) throws BadRequestException {
        return ResponseEntity.status(HttpStatus.OK).body(vmService.stop(id));
    }

    @PostMapping("/{id}/provisioned")
    @Operation(responses = {
            @ApiResponse(responseCode = "200", description = "VM provisioned"),
            @ApiResponse(responseCode = "404", description = "VM not found"),
            @ApiResponse(responseCode = "409", description = "VM cannot be provisioned in its current state")
    })
    public ResponseEntity<VmResponse> provisioned(@PathVariable Long id) throws BadRequestException {
        return ResponseEntity.status(HttpStatus.OK).body(vmService.markProvisioned(id));
    }

    @GetMapping("{id}/history")
    @Operation(responses = {
            @ApiResponse(description = "Success", responseCode = "200"),
            @ApiResponse(description = "Not found", responseCode = "404"),
            @ApiResponse(description = "Bad request", responseCode = "400")
    })
    public ResponseEntity<List<VmAuditEventResponse>> getEventsHistory(@PathVariable Long id) {
        return ResponseEntity.status(HttpStatus.OK)
                .body(vmAuditEventService.getAllEventByVmId(id));
    }
}
