package com.dgb.cloudbox.controller;

import com.dgb.cloudbox.dto.VmAuditEventResponse;
import com.dgb.cloudbox.dto.VmRequest;
import com.dgb.cloudbox.dto.VmResponse;
import com.dgb.cloudbox.entity.VirtualMachine;
import com.dgb.cloudbox.entity.VmAuditAction;
import com.dgb.cloudbox.entity.VmStatus;
import com.dgb.cloudbox.exception.ResourceNotFoundException;
import com.dgb.cloudbox.exception.VmAccessDeniedException;
import com.dgb.cloudbox.objectmother.VmRequestObjectMother;
import com.dgb.cloudbox.objectmother.VmResponseObjectMother;
import com.dgb.cloudbox.security.TestUserRegistry;
import com.dgb.cloudbox.security.VmAccessPolicy;
import com.dgb.cloudbox.service.VmAuditEventService;
import com.dgb.cloudbox.service.VmService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.hateoas.autoconfigure.HypermediaAutoConfiguration;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import tools.jackson.databind.json.JsonMapper;
import java.time.Instant;
import java.util.List;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(VmController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import({TestUserRegistry.class, VmControllerTest.PrincipalResolverConfig.class})
@ImportAutoConfiguration(HypermediaAutoConfiguration.class)
public class VmControllerTest {
    private static final Pageable DEFAULT_PAGEABLE =
            PageRequest.of(0, 20, Sort.by(Sort.Direction.ASC, "createdAt"));

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JsonMapper jsonMapper;

    @MockitoBean
    private VmService vmService;

    @MockitoBean
    private VmAccessPolicy vmAccessPolicy;

    @MockitoBean
    private VmAuditEventService vmAuditEventService;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("createVirtualMachine should create virtual machine")
    void createVirtualMachine_validRequest_returns201() throws Exception {
        VmRequest request = VmRequestObjectMother.createDefault();
        VmResponse response = VmResponseObjectMother.createDefault();

        when(vmService.createVm(any(VmRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/vms")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(999))
                .andExpect(jsonPath("$.name").value(request.getName()));

        verify(vmService).createVm(any(VmRequest.class));
    }

    @Test
    @DisplayName("createVirtualMachine should throw bad request when request is null")
    void createVirtualMachine_invalidRequest_returns400() throws Exception {
        mockMvc.perform(post("/api/vms")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(null)))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(vmService);
    }

    @Test
    @DisplayName("createVirtualMachine should throw bad request body is not valid")
    void createVirtualMachine_malformedJson_returns400() throws Exception {
        mockMvc.perform(post("/api/vms")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ not valid json"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("createVirtualMachine should return bad request when service throws it")
    void createVirtualMachine_serviceThrowsBadRequest_returns400() throws Exception {
        when(vmService.createVm(any(VmRequest.class)))
                .thenThrow(new ResponseStatusException(HttpStatus.BAD_REQUEST, "bad"));

        mockMvc.perform(post("/api/vms")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(validRequest())))
                .andExpect(status().isBadRequest());
    }

    /**
     * Valid request body.
     */
    private VmRequest validRequest() {
        VmRequest r = new VmRequest();
        r.setName("my-vm");   // adapt to your real fields and setters
        r.setCpuCores(4);
        r.setMemoryGb(8192);
        return r;
    }

    /* GET ALL */

    @Test
    @DisplayName("getAllVirtualMachines should return success when user is authenticated and has permission")
    void getAllVirtualMachines_returns200_whenCustomerIdMatchesAuthenticatedUser100() throws Exception {
        // Arrange: prepare the data and tell the mock what to return
        VmResponse response = VmResponseObjectMother.createDefault(100);
        VmResponse response2 = VmResponseObjectMother.createWithStatus(VmStatus.STOPPED);
        response2.setCustomerId(100L);
        Page<VmResponse> vmPage = new PageImpl<>(List.of(response, response2), DEFAULT_PAGEABLE, 2);

        when(vmService.getAllVms(eq(100L), isNull(), eq(DEFAULT_PAGEABLE))).thenReturn(vmPage);

        // Act: send the HTTP request
        mockMvc.perform(get("/api/vms")
                        .param("customerId", "100")
                        .accept(MediaType.APPLICATION_JSON)
                        .header("X-Test-User", "customer100"))
                // Assert: check the HTTP response
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded.vmResponseList.length()").value(2))
                .andExpect(jsonPath("$._embedded.vmResponseList[0].id").value(response.getId()))
                .andExpect(jsonPath("$._embedded.vmResponseList[0].name").value(response.getName()))
                .andExpect(jsonPath("$._embedded.vmResponseList[1].id").value(response2.getId()))
                .andExpect(jsonPath("$._embedded.vmResponseList[1].name").value(response2.getName()))
                .andExpect(jsonPath("$._embedded.vmResponseList[1].status").value("STOPPED"))
                .andExpect(jsonPath("$.page.totalElements").value(2))
                .andExpect(jsonPath("$.page.size").value(20))
                .andExpect(jsonPath("$._links.self.href").exists());

        // Assert: check the controller really called the service
        verify(vmService).getAllVms(eq(100L), isNull(), eq(DEFAULT_PAGEABLE));
    }

    @Test
    @DisplayName("getAllVirtualMachines should return success when user is authenticated and match customer id")
    void getAllVirtualMachines_returns200_whenCustomerIdMatchesAuthenticatedUser200() throws Exception {
        // Arrange: prepare the data and tell the mock what to return
        VmResponse response = VmResponseObjectMother.createDefault(200);
        VmResponse response2 = VmResponseObjectMother.createWithStatus(VmStatus.STOPPED);
        response2.setCustomerId(200L);
        Page<VmResponse> vmPage = new PageImpl<>(List.of(response, response2), DEFAULT_PAGEABLE, 2);

        when(vmService.getAllVms(eq(200L), isNull(), eq(DEFAULT_PAGEABLE))).thenReturn(vmPage);

        // Act: send the HTTP request
        mockMvc.perform(get("/api/vms")
                        .param("customerId", "200")
                        .accept(MediaType.APPLICATION_JSON)
                        .header("X-Test-User", "customer200"))
                // Assert: check the HTTP response
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded.vmResponseList.length()").value(2))
                .andExpect(jsonPath("$._embedded.vmResponseList[0].id").value(response.getId()))
                .andExpect(jsonPath("$._embedded.vmResponseList[0].name").value(response.getName()))
                .andExpect(jsonPath("$._embedded.vmResponseList[1].id").value(response2.getId()))
                .andExpect(jsonPath("$._embedded.vmResponseList[1].name").value(response2.getName()))
                .andExpect(jsonPath("$._embedded.vmResponseList[1].status").value("STOPPED"))
                .andExpect(jsonPath("$.page.totalElements").value(2))
                .andExpect(jsonPath("$.page.size").value(20))
                .andExpect(jsonPath("$._links.self.href").exists());

        // Assert: check the controller really called the service
        verify(vmService).getAllVms(eq(200L), isNull(), eq(DEFAULT_PAGEABLE));
    }

    @Test
    @DisplayName("getAllVirtualMachines should return success when user is authenticated and is admin")
    void getAllVirtualMachines_returns200_whenCustomerIdMatchesAuthenticatedUserAdmin() throws Exception {
        // Arrange: prepare the data and tell the mock what to return
        VmResponse response = VmResponseObjectMother.createDefault(200);
        VmResponse response2 = VmResponseObjectMother.createWithStatus(VmStatus.STOPPED);
        response2.setCustomerId(100L);
        Page<VmResponse> vmPage = new PageImpl<>(List.of(response, response2), DEFAULT_PAGEABLE, 2);

        when(vmService.getAllVms(isNull(), isNull(), eq(DEFAULT_PAGEABLE))).thenReturn(vmPage);

        // Act: send the HTTP request
        mockMvc.perform(get("/api/vms")
                        .accept(MediaType.APPLICATION_JSON)
                        .header("X-Test-User", "admin"))
                // Assert: check the HTTP response
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded.vmResponseList.length()").value(2))
                .andExpect(jsonPath("$._embedded.vmResponseList[0].id").value(response.getId()))
                .andExpect(jsonPath("$._embedded.vmResponseList[0].name").value(response.getName()))
                .andExpect(jsonPath("$._embedded.vmResponseList[1].id").value(response2.getId()))
                .andExpect(jsonPath("$._embedded.vmResponseList[1].name").value(response2.getName()))
                .andExpect(jsonPath("$._embedded.vmResponseList[1].status").value("STOPPED"))
                .andExpect(jsonPath("$.page.totalElements").value(2))
                .andExpect(jsonPath("$.page.size").value(20))
                .andExpect(jsonPath("$._links.self.href").exists());

        // Assert: check the controller really called the service
        verify(vmService).getAllVms(isNull(), isNull(), eq(DEFAULT_PAGEABLE));
    }

    @Test
    @DisplayName("getAllVirtualMachines should return empty when no vms is found")
    void getAllVirtualMachines_noVms_returnsEmptyPage() throws Exception {
        // Arrange
        when(vmService.getAllVms(eq(100L), isNull(), eq(DEFAULT_PAGEABLE)))
                .thenReturn(new PageImpl<>(List.of(), DEFAULT_PAGEABLE, 0));

        // Act + Assert
        mockMvc.perform(get("/api/vms")
                        .param("customerId", "100")
                        .accept(MediaType.APPLICATION_JSON)
                        .header("X-Test-User", "customer100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded").doesNotExist())
                .andExpect(jsonPath("$.page.totalElements").value(0))
                .andExpect(jsonPath("$.page.totalPages").value(0))
                .andExpect(jsonPath("$._links.self.href").exists());

        verify(vmService).getAllVms(eq(100L), isNull(), eq(DEFAULT_PAGEABLE));
    }

    @Test
    @DisplayName("getAllVirtualMachines should pass filters to the service")
    void getAllVirtualMachines_withFilters_passesThemToService() throws Exception {
        // Arrange
        when(vmService.getAllVms(eq(100L), eq(VmStatus.STOPPED), any(Pageable.class)))
                .thenReturn(Page.empty());

        // Act + Assert
        mockMvc.perform(get("/api/vms")
                        .param("customerId", "100")
                        .param("status", "STOPPED")
                        .accept(MediaType.APPLICATION_JSON)
                        .header("X-Test-User", "customer100"))
                .andExpect(status().isOk());

        verify(vmService).getAllVms(eq(100L), eq(VmStatus.STOPPED), any(Pageable.class));
    }

    @Test
    @DisplayName("getAllVirtualMachines should build correct pageable with paging and sort")
    void getAllVirtualMachines_customPagingAndSort_buildsCorrectPageable() throws Exception {
        // Arrange
        when(vmService.getAllVms(eq(100L), any(), any(Pageable.class))).thenReturn(Page.empty());

        // Act
        mockMvc.perform(get("/api/vms")
                        .param("page", "3")
                        .param("size", "5")
                        .param("sortBy", "name")
                        .param("direction", "desc")
                        .param("customerId", "100")
                        .accept(MediaType.APPLICATION_JSON)
                        .header("X-Test-User", "customer100"))
                .andExpect(status().isOk());

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(vmService).getAllVms(eq(100L), isNull(), captor.capture());

        // Assert
        Pageable used = captor.getValue();
        assertEquals(2, used.getPageNumber());   // page 3 (1-based) becomes 2 (0-based)
        assertEquals(5, used.getPageSize());
        assertEquals(Sort.Direction.DESC, used.getSort().getOrderFor("name").getDirection());
    }

    @Test
    @DisplayName("getAllVirtualMachines should return bad request when sort is invalid")
    void getAllVirtualMachines_invalidSortBy_returns400() throws Exception {
        // Act + Assert
        mockMvc.perform(get("/api/vms")
                        .param("sortBy", "notAField")
                        .param("customerId", "100")
                        .accept(MediaType.APPLICATION_JSON)
                        .header("X-Test-User", "customer100"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(vmService);
    }

    @Test
    @DisplayName("getAllVirtualMachines should return bad request when status is invalid")
    void getAllVirtualMachines_invalidStatus_returns400() throws Exception {
        // Act + Assert
        mockMvc.perform(get("/api/vms")
                        .param("status", "NOT_A_STATUS")
                        .param("customerId", "100")
                        .accept(MediaType.APPLICATION_JSON)
                        .header("X-Test-User", "customer100"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(vmService);
    }

    @Test
    @DisplayName("getAllVirtualMachines should return bad request when page is invalid")
    void getAllVirtualMachines_pageZero_returns400() throws Exception {
        // Act + Assert
        mockMvc.perform(get("/api/vms")
                        .param("page", "0")   // violates @Min(1)
                        .param("customerId", "100")
                        .accept(MediaType.APPLICATION_JSON)
                        .header("X-Test-User", "customer100"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(vmService);
    }

    @Test
    @DisplayName("getAllVirtualMachines should return bad request service throws it")
    void getAllVirtualMachines_serviceThrowsBadRequest_returns400() throws Exception {
        // Act + Assert// Act + Assert
        when(vmService.getAllVms(eq(100L), any(), any(Pageable.class)))
                .thenThrow(new ResponseStatusException(HttpStatus.BAD_REQUEST, "bad"));

        mockMvc.perform(get("/api/vms")
                        .param("customerId", "100")
                        .accept(MediaType.APPLICATION_JSON)
                        .header("X-Test-User", "customer100"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("getAllVirtualMachines should return not found when url is invalid")
    void getAllVirtualMachines_wrongUrl_returns404() throws Exception {
        // Act + Assert
        mockMvc.perform(get("/api/vmss")
                        .param("customerId", "100")
                        .accept(MediaType.APPLICATION_JSON)
                        .header("X-Test-User", "customer100"))
                .andExpect(status().isNotFound());

        verifyNoInteractions(vmService);
    }

    @Test
    @DisplayName("getAllVirtualMachines should return forbidden when user has no permission")
    void getAllVirtualMachines_returns403_whenUser100HasNoPermission() throws Exception {
        // Act: customer100 asks for customer 200's VMs
        doThrow(new VmAccessDeniedException("forbidden"))
                .when(vmAccessPolicy).resolveCustomerId(any(), eq(200L));

        mockMvc.perform(get("/api/vms")
                        .param("customerId", "200")
                        .accept(MediaType.APPLICATION_JSON)
                        .header("X-Test-User", "customer100"))
                .andDo(print())
                // Assert: request is rejected
                .andExpect(status().isForbidden());

        // Assert: the controller never reached the service
        verifyNoInteractions(vmService);
    }

    @Test
    @DisplayName("getAllVirtualMachines should return bad request when user has no permission")
    void getAllVirtualMachines_returns403_whenUser200HasNoPermission() throws Exception {
        // Act: customer100 asks for customer 200's VMs
        doThrow(new VmAccessDeniedException("forbidden"))
                .when(vmAccessPolicy).resolveCustomerId(any(), eq(100L));

        mockMvc.perform(get("/api/vms")
                        .param("customerId", "100")
                        .accept(MediaType.APPLICATION_JSON)
                        .header("X-Test-User", "customer200"))
                .andDo(print())
                // Assert: request is rejected
                .andExpect(status().isForbidden());

        // Assert: the controller never reached the service
        verifyNoInteractions(vmService);
    }

    /* GET ID */

    @Test
    @DisplayName("getVirtualMachine should return success")
    void getVirtualMachine_validRequest_returns200() throws Exception {
        // Arrange: prepare the data and tell the mock what to return
        VmResponse response = VmResponseObjectMother.createDefault();

        when(vmService.getVm(anyLong())).thenReturn(response);
        // Act: send the HTTP request
        mockMvc.perform(get("/api/vms/{id}", response.getId())
                        .accept(MediaType.APPLICATION_JSON))
                // Assert: check the HTTP response
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(response.getId()))
                .andExpect(jsonPath("$.name").value(response.getName()));

        // Assert: check the controller really called the service
        verify(vmService).getVm(response.getId());
    }

    @Test
    @DisplayName("getVirtualMachine should return empty when no vm is found")
    void getVirtualMachines_noVms_returnEmptyObject() throws Exception {
        // Arrange
        when(vmService.getVm(1L)).thenReturn(new VmResponse());

        // Act
        mockMvc.perform(get("/api/vms/{id}", 1L)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").exists());
    }

    @Test
    @DisplayName("getVirtualMachine should not found when id is invalid")
    void getVirtualMachine_invalidId_returns404() throws Exception {
        // Act + Assert
        when(vmService.getVm(99L))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND));

        mockMvc.perform(get("/api/vms/{id}", 99L))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("getVirtualMachines should return bad request whe service throws it")
    void getVirtualMachine_serviceThrowsBadRequest_returns400() throws Exception {
        // Act + Assert
        mockMvc.perform(get("/api/vms/{id}", "abc"))   // not a number
                .andExpect(status().isBadRequest());

        verifyNoInteractions(vmService);
    }

    /* DELETE ID */

    @Test
    @DisplayName("deleteVirtualMachine should return 201")
    void deleteVirtualMachine_validRequest_returns201() throws Exception {
        // Arrange
        doNothing().when(vmService).deleteVm(1L);

        // Act: send the HTTP request
        mockMvc.perform(delete("/api/vms/{id}", 1L))
                .andExpect(status().isNoContent());

        // Assert: check the controller really called the service
        verify(vmService).deleteVm(1L);
    }

    @Test
    @DisplayName("deleteVirtualMachine should return not found when id is not found")
    void deleteVirtualMachine_invalidId_returns404() throws Exception {
        // Act + Assert
        doThrow(new ResponseStatusException(HttpStatus.NOT_FOUND))
                .when(vmService).deleteVm(99L);

        mockMvc.perform(delete("/api/vms/{id}", 99L))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("deleteVirtualMachine should return bad request when service throws it")
    void deleteVirtualMachine_serviceThrowsBadRequest_returns400() throws Exception {
        // Act + Assert
        mockMvc.perform(delete("/api/vms/{id}", "abc"))   // not a number
                .andExpect(status().isBadRequest());

        verifyNoInteractions(vmService);
    }

    /* UPDATE ID*/

    @Test
    @DisplayName("updateVirtualMachine should return success")
    void updateVirtualMachine_validRequest_returns200() throws Exception {
        // Arrange
        VmRequest request = VmRequestObjectMother.createDefault();
        VmResponse response = VmResponseObjectMother.createWithStatus(VmStatus.PROVISIONING);

        // Act
        when(vmService.updateVm(eq(999L), any(VmRequest.class))).thenReturn(response);

        // Assert
        mockMvc.perform(put("/api/vms/{id}", 999L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(request)))
                .andDo(print()) // To debug and see what is being sent as body
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customerId").value(request.getCustomerId()))
                .andExpect(jsonPath("$.name").value(request.getName()))
                .andExpect(jsonPath("$.status").value(response.getStatus().name()));

        verify(vmService).updateVm(eq(999L), any(VmRequest.class));
    }

    @Test
    @DisplayName("updateVirtualMachine should return bad request when the request is invalid")
    void updateVirtualMachine_invalidRequest_returns400() throws Exception {
        // Act + Assert
        mockMvc.perform(put("/api/vms/{id}", 999L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(null)))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(vmService);
    }

    @Test
    @DisplayName("updateVirtualMachine should return bad request when json is malformed")
    void updateVirtualMachine_malformedJson_returns400() throws Exception {
        // Act + Assert
        mockMvc.perform(put("/api/vms/{id}", 999L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ not valid json"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("updateVirtualMachine should return bad request when service throws it")
    void updateVirtualMachine_serviceThrowsBadRequest_returns400() throws Exception {
        // Act + Assert
        when(vmService.updateVm(eq(999L), any(VmRequest.class)))
                .thenThrow(new ResponseStatusException(HttpStatus.BAD_REQUEST, "bad"));

        mockMvc.perform(put("/api/vms/{id}", 999L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(validRequest())))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("updateVirtualMachine should return conflict when concurrency modification happens")
    void updateVirtualMachine_concurrentModification_returns409() throws Exception {
        // Arrange
        VmRequest request = VmRequestObjectMother.createDefault();

        // Act
        when(vmService.updateVm(eq(999L), any(VmRequest.class)))
                .thenThrow(new ObjectOptimisticLockingFailureException(VirtualMachine.class, 999L));

        // Assert
        mockMvc.perform(put("/api/vms/{id}", 999L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Concurrent modification"));
    }

    @Test
    @DisplayName("GET history returns 200 and the events in the order the service returned them")
    void getEventsHistory_returnsEventsInOrder() throws Exception {
        when(vmAuditEventService.getAllEventByVmId(1L)).thenReturn(List.of(
                response(10L, 1L, VmAuditAction.START, null, VmStatus.PROVISIONING, Instant.parse("2024-01-01T10:00:00Z")),
                response(11L, 1L, VmAuditAction.START, VmStatus.STOPPED, VmStatus.RUNNING, Instant.parse("2024-01-01T10:05:00Z"))));

        mockMvc.perform(get("/api/vms/{id}/history", 1L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(10))
                .andExpect(jsonPath("$[0].action").value("START"))
                .andExpect(jsonPath("$[1].id").value(11))
                .andExpect(jsonPath("$[1].action").value("START"))
                .andExpect(jsonPath("$[1].previousStatus").value("STOPPED"))
                .andExpect(jsonPath("$[1].newStatus").value("RUNNING"));
    }

    @Test
    @DisplayName("GET history returns 200 and an empty array when the VM has no events")
    void getEventsHistory_noEvents_returnsEmptyArray() throws Exception {
        when(vmAuditEventService.getAllEventByVmId(1L)).thenReturn(List.of());

        mockMvc.perform(get("/api/vms/{id}/history", 1L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    @DisplayName("GET history passes the path variable to the service")
    void getEventsHistory_delegatesIdToService() throws Exception {
        when(vmAuditEventService.getAllEventByVmId(42L)).thenReturn(List.of());

        mockMvc.perform(get("/api/vms/{id}/history", 42L))
                .andExpect(status().isOk());

        verify(vmAuditEventService).getAllEventByVmId(42L);
    }

    @Test
    @DisplayName("GET history returns 404 when the service reports the VM does not exist")
    void getEventsHistory_vmNotFound_returns404() throws Exception {
        when(vmAuditEventService.getAllEventByVmId(999L))
                .thenThrow(new ResourceNotFoundException("Virtual Machine with id " + 999 + " not found"));

        mockMvc.perform(get("/api/vms/{id}/history", 999L))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("GET history returns 400 when the id is not a number")
    void getEventsHistory_nonNumericId_returns400() throws Exception {
        mockMvc.perform(get("/api/vms/{id}/history", "abc"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(vmAuditEventService);
    }

    @Test
    @DisplayName("POST to the history endpoint is not allowed")
    void getEventsHistory_postNotAllowed() throws Exception {
        mockMvc.perform(post("/api/vms/{id}/history", 1L))
                .andExpect(status().isMethodNotAllowed());

        verifyNoInteractions(vmAuditEventService);
    }

    /**
     * To build the response.
     *
     * @param id of the event
     * @param vmId of the event
     * @param action of the event can be START, STOP and PROVISIONING_COMPLETE
     * @param previousStatus found in the database
     * @param newStatus sent by the request
     * @param occurredAt the data the last status changed
     *
     * @return Vm Audit Response object
     */
    private VmAuditEventResponse response(Long id, Long vmId, VmAuditAction action,
                                          VmStatus previousStatus, VmStatus newStatus,
                                          Instant occurredAt) {
        return new VmAuditEventResponse(id, vmId, action, previousStatus,
                newStatus, occurredAt, "dev-test", "1");
    }

    /**
     * Configuration to run Authentication as parameter of the controller.
     *
     */
    @TestConfiguration
    static class PrincipalResolverConfig implements WebMvcConfigurer {
        @Override
        public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
            resolvers.add(new AuthenticationPrincipalArgumentResolver());
        }
    }
}
