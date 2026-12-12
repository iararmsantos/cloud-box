package com.dgb.cloudbox.util;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.util.Set;

/**
 * Configure page requests.
 *
 * @author Iara Santos
 */
public final class VmPageRequests {
    private static final Set<String> ALLOWED_SORT_FIELDS =
            Set.of("createdAt", "name", "status");

    private VmPageRequests() {}

    /**
     * Get a pageable objects from details.
     *
     * @param page of the results.
     * @param size amount of items in the page
     * @param sortBy property to sort
     * @param direction sort direction (asc, desc)
     *
     * @return Pageable object
     */
    public static Pageable of(int page, int size, String sortBy, String direction) {
        if (!ALLOWED_SORT_FIELDS.contains(sortBy)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid sort by: " + sortBy);
        }
        // convert direction to constant
        Sort.Direction sortDirection =
                "asc".equalsIgnoreCase(direction)
                        ? Sort.Direction.ASC
                        : Sort.Direction.DESC;

        return PageRequest.of(page - 1, size, Sort.by(sortDirection, sortBy));
    }
}
