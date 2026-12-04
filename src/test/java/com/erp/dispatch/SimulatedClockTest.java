package com.erp.dispatch;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
        assertThrows(IllegalArgumentException.class, () -> clock.schedule(START, () -> {}));
    }

    @Test
    void runsDueActionsInTimeOrderAtTheirOwnTime() {
        SimulatedClock clock = new SimulatedClock(START);
        List<String> log = new ArrayList<>();
        clock.schedule(START.plusSeconds(30), () -> log.add("late@" + clock.now()));
        clock.schedule(START.plusSeconds(10), () -> log.add("early@" + clock.now()));
        clock.schedule(START.plusSeconds(10), () -> log.add("early-second@" + clock.now()));

        clock.advance(Duration.ofSeconds(60));

        assertEquals(List.of(
                "early@" + START.plusSeconds(10),
                "early-second@" + START.plusSeconds(10),
                "late@" + START.plusSeconds(30)), log);
        assertEquals(START.plusSeconds(60), clock.now());
    }

    @Test
    void doesNotRunActionsThatAreNotDueYet() {
        SimulatedClock clock = new SimulatedClock(START);
        List<String> log = new ArrayList<>();
        clock.schedule(START.plusSeconds(100), () -> log.add("free"));

        clock.advance(Duration.ofSeconds(99));
        assertTrue(log.isEmpty());

        clock.advance(Duration.ofSeconds(1));
        assertEquals(List.of("free"), log);
    }
}
