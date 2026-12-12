package com.dgb.cloudbox.controller;

import com.dgb.cloudbox.dto.VmResponse;
import com.dgb.cloudbox.entity.VmStatus;
import com.dgb.cloudbox.exception.VmAccessDeniedException;
import com.dgb.cloudbox.objectmother.VmResponseObjectMother;
import com.dgb.cloudbox.security.TestUserRegistry;
import com.dgb.cloudbox.security.VmAccessPolicy;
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
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import java.util.List;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(CustomerVmController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import({TestUserRegistry.class, CustomerVmControllerTest.PrincipalResolverConfig.class})
@ImportAutoConfiguration(HypermediaAutoConfiguration.class)
class CustomerVmControllerTest {
    private static final Pageable DEFAULT_PAGEABLE =
            PageRequest.of(0, 20, Sort.by(Sort.Direction.ASC, "createdAt"));

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private VmService vmService;

    @MockitoBean
    private VmAccessPolicy vmAccessPolicy;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("getCustomerVms with default params and customer as path param should return success")
    void getCustomerVms_defaultParams_usesPathCustomerId() throws Exception {
        VmResponse response = VmResponseObjectMother.createDefault(100);
        when(vmService.getAllVms(eq(100L), isNull(), eq(DEFAULT_PAGEABLE)))
                .thenReturn(new PageImpl<>(List.of(response), DEFAULT_PAGEABLE, 1));

        mockMvc.perform(get("/api/customers/{customerId}/vms", 100L)
                        .accept(MediaType.APPLICATION_JSON)
                        .header("X-Test-User", "customer100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded.vmResponseList.length()").value(1))
                .andExpect(jsonPath("$._embedded.vmResponseList[0].name").value(response.getName()))
                .andExpect(jsonPath("$.page.totalElements").value(1));

        verify(vmService).getAllVms(eq(100L), isNull(), eq(DEFAULT_PAGEABLE));
    }

    @Test
    @DisplayName("getCustomerVms with status and page should call service with these params")
    void getCustomerVms_withStatusAndPaging_passesThemToService() throws Exception {
        when(vmService.getAllVms(eq(100L), any(), any(Pageable.class))).thenReturn(Page.empty());

        mockMvc.perform(get("/api/customers/{customerId}/vms", 100L)
                        .param("status", "STOPPED")
                        .param("page", "2")
                        .param("size", "5")
                        .accept(MediaType.APPLICATION_JSON)
                        .header("X-Test-User", "customer100"))
                .andExpect(status().isOk());

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(vmService).getAllVms(eq(100L), eq(VmStatus.STOPPED), captor.capture());
        assertEquals(1, captor.getValue().getPageNumber());
        assertEquals(5, captor.getValue().getPageSize());
    }

    @Test
    @DisplayName("getCustomerVms should throw bad request when sort by attribute does not exist")
    void getCustomerVms_invalidSortBy_returns400() throws Exception {
        mockMvc.perform(get("/api/customers/{customerId}/vms", 100L)
                        .param("sortBy", "notAField")
                        .accept(MediaType.APPLICATION_JSON)
                        .header("X-Test-User", "customer100"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(vmService);
    }

    @Test
    @DisplayName("getCustomerVms should throw bad request when customer id is not a number")
    void getCustomerVms_nonNumericCustomerId_returns400() throws Exception {
        mockMvc.perform(get("/api/customers/{customerId}/vms", "abc")
                        .accept(MediaType.APPLICATION_JSON)
                        .header("X-Test-User", "customer100"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(vmService);
    }

    @Test
    @DisplayName("getCustomerVms should throw bad request when status is invalid")
    void getCustomerVms_invalidStatus_returns400() throws Exception {
        mockMvc.perform(get("/api/customers/{customerId}/vms", 7L)
                        .param("status", "NOPE")
                        .accept(MediaType.APPLICATION_JSON)
                        .header("X-Test-User", "customer100"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(vmService);
    }

    @Test
    @DisplayName("getCustomerVms return null when vm does not exist")
    void getCustomerVms_noVms_returnsEmptyPage() throws Exception {
        when(vmService.getAllVms(eq(100L), isNull(), eq(DEFAULT_PAGEABLE)))
                .thenReturn(new PageImpl<>(List.of(), DEFAULT_PAGEABLE, 0));

        mockMvc.perform(get("/api/customers/{customerId}/vms", 100L)
                        .accept(MediaType.APPLICATION_JSON)
                        .header("X-Test-User", "customer100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded").doesNotExist())
                .andExpect(jsonPath("$.page.totalElements").value(0));
    }

    @Test
    @DisplayName("getCustomerVms return forbidden when user has no permission")
    void getCustomerVms_returns403_whenUserHasNoPermission() throws Exception {
        // Act: customer100 asks for customer 200's VMs
        doThrow(new VmAccessDeniedException("forbidden"))
                .when(vmAccessPolicy).resolveCustomerId(any(), eq(200L));

        mockMvc.perform(get("/api/customers/{customerId}/vms", 200L)
                        .accept(MediaType.APPLICATION_JSON)
                        .header("X-Test-User", "customer100"))
                .andExpect(status().isForbidden());

        // Assert: the controller never reached the service
        verifyNoInteractions(vmService);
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