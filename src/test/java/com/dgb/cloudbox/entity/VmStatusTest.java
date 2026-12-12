package com.dgb.cloudbox.entity;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Class to test allowed status transitions.
 *
 * @author Iara Santos
 */
public class VmStatusTest {
    /**
     * All allowed status transitions.
     */
    @ParameterizedTest(name = "{0} -> {1} allowed: {2}")
    @CsvSource({
            "PROVISIONING, PROVISIONING, false",
            "PROVISIONING, RUNNING,      false",
            "PROVISIONING, STOPPED,      true",

            "RUNNING,      PROVISIONING, false",
            "RUNNING,      RUNNING,      false",
            "RUNNING,      STOPPED,      true",

            "STOPPED,      PROVISIONING, true",
            "STOPPED,      RUNNING,      true",
            "STOPPED,      STOPPED,      false"
    })

    /**
     * Validate if an existent status can transition to a request status.
     *
     * @param from the existent status
     * @param to the requested status
     * @param expected the expected result from the transition (true, false)
     *
     */
    void canTransitionTo_shouldMatchTransitionTable(VmStatus from, VmStatus to, boolean expected) {
        assertEquals(expected, from.canTransitionTo(to));
    }
}
