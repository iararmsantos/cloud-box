package com.dgb.cloudbox.repository;

import com.dgb.cloudbox.messaging.OutboxEvent;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DataJpaTest
class OutboxEventRepositoryTest {

    @Autowired
    private OutboxEventRepository repository;

    @Test
    void shouldExcludeEventsThatReachedTheRetryLimit() {
        OutboxEvent eligible = new OutboxEvent("eligible", 1L);
        for (int i = 0; i < 9; i++) eligible.recordFailure();

        OutboxEvent exhausted = new OutboxEvent("exhausted", 2L);
        for (int i = 0; i < 10; i++) exhausted.recordFailure();

        repository.saveAll(List.of(eligible, exhausted));

        List<OutboxEvent> result = repository
                .findTop50ByPublishedAtIsNullAndRetryCountLessThanOrderById(10);

        assertEquals(List.of("eligible"),
                result.stream().map(OutboxEvent::getEventId).toList());
    }
}
