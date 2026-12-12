package com.dgb.cloudbox.security;

import org.springframework.stereotype.Component;
import java.util.Map;
import java.util.Optional;

/**
 * In-memory registry of predefined users for authentication and authorization testing.
 *
 * <p>Provides test customer and administrator accounts with their corresponding
 * roles and customer identifiers. Users are stored in an immutable map and
 * can be retrieved by username.</p>
 *
 * <p>This implementation is intended for development and testing purposes,
 * not production authentication.</p>
 */
@Component
public class TestUserRegistry {
    /** Authority assigned to customer accounts. */
    private static final String CUSTOMER_ROLE = "ROLE_CUSTOMER";
    /** Authority assigned to administrator accounts. */
    private static final String ADMIN_ROLE = "ROLE_ADMIN";

    private final Map<String, AuthenticatedCustomer> userByUsername;

    /**
     * Initializes the registry with predefined test users.
     *
     * <p>Registers two customer accounts and one administrator account.
     * The administrator does not belong to a specific customer.</p>
     */
    public TestUserRegistry() {
        this.userByUsername = Map.of("customer100", AuthenticatedCustomer.withRole("customer100", 100L, CUSTOMER_ROLE),
                "customer200", AuthenticatedCustomer.withRole("customer200", 200L, CUSTOMER_ROLE),
                "admin", AuthenticatedCustomer.withRole("admin", null, ADMIN_ROLE)
        );
    }

    /**
     * Retrieves an authenticated customer by username.
     *
     * @param username username used to identify the registered user
     *
     * @return an Optional containing the authenticated customer if found,
     *         or an empty Optional if the username is null or not registered
     */
    public Optional<AuthenticatedCustomer> findByUsername(String username) {
        if (username == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(userByUsername.get(username));
    }
}
