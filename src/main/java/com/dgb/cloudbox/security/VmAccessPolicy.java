package com.dgb.cloudbox.security;

import com.dgb.cloudbox.exception.VmAccessDeniedException;
import org.springframework.stereotype.Component;

/**
 * Defines access policies for virtual machine operations based on the
 * authenticated user's role and customer identity.
 *
 * <p>Administrators can access virtual machines across customers, while
 * regular customers are restricted to virtual machines belonging to
 * their own customer account.</p>
 */
@Component
public class VmAccessPolicy {
    /** Authority assigned to administrator accounts. */
    private static final String ADMIN_ROLE = "ROLE_ADMIN";

    /**
     * Checks whether the authenticated user has administrator privileges.
     *
     * @param user authenticated customer to evaluate
     *
     * @return true if the user has the administrator role, false otherwise
     */
    public boolean isAdmin(AuthenticatedCustomer user) {
        return user != null && user.authorities().stream()
                .anyMatch(a -> ADMIN_ROLE.equals(a.getAuthority()));
    }

    /**
     * Resolves the customer ID used to restrict virtual machine access.
     *
     * <p>Administrators can optionally request virtual machines belonging
     * to a specific customer. Regular customers can only access their own
     * virtual machines, regardless of the requested customer ID.</p>
     *
     * @param user       authenticated user requesting access
     * @param requestedId optional customer ID requested for filtering
     * @return the customer ID to use for filtering, or null when an
     *         administrator requests access without a customer filter
     * @throws VmAccessDeniedException if the user is not authenticated
     *         or attempts to access another customer's virtual machines
     */
    public Long resolveCustomerId(AuthenticatedCustomer user, Long requestedId) {
        if (user == null) {
            throw new VmAccessDeniedException("You are not authorized to access this virtual machine.");
        }
        if (isAdmin(user)) {
            return requestedId;
        }
        if (requestedId != null && !requestedId.equals(user.customerId())) {
            throw new VmAccessDeniedException("You are not authorized to access this virtual machine.");
        }
        return user.customerId();
    }
}
