package com.erp.dispatch;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SimulatedClockTest {
    private static final Instant START = Instant.parse("2026-01-01T08:00:00Z");

    @Test
    void startsAtTheGivenTimeAndOnlyMovesWhenAdvanced() {
        SimulatedClock clock = new SimulatedClock(START);
        assertEquals(START, clock.now());

        clock.advance(Duration.ofMinutes(5));
        assertEquals(START.plusSeconds(300), clock.now());

        clock.advanceTo(START.plusSeconds(400));
        assertEquals(START.plusSeconds(400), clock.now());
    }

    @Test
    void refusesToGoBackwards() {
        SimulatedClock clock = new SimulatedClock(START);
        clock.advance(Duration.ofSeconds(10));

        assertThrows(IllegalArgumentException.class, () -> clock.advance(Duration.ofSeconds(-1)));
        assertThrows(IllegalArgumentException.class, () -> clock.advanceTo(START));
    }
}
