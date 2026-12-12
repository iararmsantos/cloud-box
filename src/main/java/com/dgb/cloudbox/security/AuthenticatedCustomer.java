package com.dgb.cloudbox.security;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import java.util.List;

/**
 * Represents an authenticated customer within the security context.
 *
 * @param username    the authenticated customer's username
 * @param customerId  the unique identifier of the customer
 * @param authorities the security authorities granted to the customer
 */
public record AuthenticatedCustomer(String username, Long customerId,
                                    List<GrantedAuthority> authorities) {
    /**
     * Creates an authenticated customer with a single granted role.
     *
     * @param username   the authenticated customer's username
     * @param customerId the unique identifier of the customer
     * @param role       the role granted to the customer
     * @return an authenticated customer with the specified role
     */
    public static AuthenticatedCustomer withRole(String username, Long customerId, String role) {
        return new AuthenticatedCustomer(username, customerId, List.of(new SimpleGrantedAuthority(role)));
    }
}
