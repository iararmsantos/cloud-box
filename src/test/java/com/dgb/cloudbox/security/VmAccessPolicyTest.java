package com.dgb.cloudbox.security;

import com.dgb.cloudbox.exception.VmAccessDeniedException;
import org.junit.Test;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.assertj.core.api.AssertionsForClassTypes.assertThat;
import static org.assertj.core.api.AssertionsForClassTypes.assertThatThrownBy;

public class VmAccessPolicyTest {

    private final VmAccessPolicy policy = new VmAccessPolicy();

    private final AuthenticatedCustomer customer100 =
            AuthenticatedCustomer.withRole("customer100", 100L, "ROLE_CUSTOMER");
    private final AuthenticatedCustomer admin =
            AuthenticatedCustomer.withRole("admin", null, "ROLE_ADMIN");

    @Test
    @DisplayName("resolveCustomerId allow access vm with its customer id")
    public void customerCanAccessOwnId() {
        assertThat(policy.resolveCustomerId(customer100, 100L)).isEqualTo(100L);
    }

    @Test
    @DisplayName("resolveCustomerId allow access vm with its customer id when id is null")
    public void customerWithoutParamIsScopedToOwnId() {
        assertThat(policy.resolveCustomerId(customer100, null)).isEqualTo(100L);
    }

    @Test
    @DisplayName("resolveCustomerId does not allow access vm with different customer id")
    public void customerCannotAccessOtherCustomer() {
        assertThatThrownBy(() -> policy.resolveCustomerId(customer100, 200L))
                .isInstanceOf(VmAccessDeniedException.class);
    }

    @ParameterizedTest
    @ValueSource(longs = {100L, 200L})
    @DisplayName("resolveCustomerId allow access to all vms when admin role")
    public void adminCanAccessAnyCustomer(long id) {
        assertThat(policy.resolveCustomerId(admin, id)).isEqualTo(id);
    }

    @Test
    @DisplayName("resolveCustomerId allow access to all vms when customer is admin when default params")
    public void adminWithoutParamGetsNoFilter() {
        assertThat(policy.resolveCustomerId(admin, null)).isNull();
    }

    @Test
    @DisplayName("resolveCustomerId does not allow access when customer is null")
    public void anonymousIsDenied() {
        assertThatThrownBy(() -> policy.resolveCustomerId(null, 100L))
                .isInstanceOf(VmAccessDeniedException.class);
    }
}
