package com.dgb.cloudbox.security;

import java.io.IOException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Servlet filter that authenticates test customers using a custom HTTP request header.
 *
 * <p>When a valid username is provided through the test user header, the filter
 * retrieves the corresponding customer from the test user registry and sets
 * the authentication in the Spring Security context.</p>
 *
 * <p>This filter is intended for development and testing purposes.</p>
 */
@Component
public class AuthenticationFilter extends OncePerRequestFilter {
    /**
     * HTTP header used to identify the test customer making the request.
     */
    public static final String TEST_USER_HEADER = "X-Test-User";
    private final TestUserRegistry testUserRegistry;

    /**
     * Creates the authentication filter with the test user registry dependency.
     *
     * @param testUserRegistry registry used to retrieve registered test customers
     */
    public AuthenticationFilter(TestUserRegistry testUserRegistry) {
        this.testUserRegistry = testUserRegistry;
    }

    /**
     * Processes each HTTP request and establishes the customer's authentication
     * when a valid test username is provided.
     *
     * <p>If the username exists in the registry, an authentication token is
     * created and stored in the Spring Security context before continuing
     * the filter chain.</p>
     *
     * <p>The security context is always cleared after request processing to
     * prevent authentication data from leaking between requests.</p>
     *
     * @param request           incoming HTTP request
     * @param response          outgoing HTTP response
     * @param filterChain       chain of filters to continue processing the request
     * @throws ServletException if servlet processing fails
     * @throws IOException      if an I/O error occurs during request processing
     */
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        try {
            String username = request.getHeader(TEST_USER_HEADER);

            if (username != null && !username.isBlank()) {
                testUserRegistry.findByUsername(username.trim()).ifPresent(customer -> {
                    UsernamePasswordAuthenticationToken authenticationToken =
                            new UsernamePasswordAuthenticationToken(
                                    customer, null, customer.authorities()
                            );
                    SecurityContextHolder.getContext().setAuthentication(authenticationToken);
                });
            }
            filterChain.doFilter(request, response);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }
}
