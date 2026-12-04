package com.erp.dispatch;

import com.erp.core.Ambulance;
import com.erp.core.Station;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AmbulanceFleetTest {
    private static final Instant START = Instant.parse("2026-01-01T08:00:00Z");
    private final SimulatedClock clock = new SimulatedClock(START);
    private final Ambulance first = new Ambulance(1, 10, 0, true);
    private final Ambulance second = new Ambulance(2, 10, 1, true);
    private final Ambulance outOfService = new Ambulance(3, 10, 2, false);

    @Test
    void ambulancesInServiceStartAvailable() {
        AmbulanceFleet fleet = new AmbulanceFleet(clock, List.of(first, second, outOfService));

        assertEquals(List.of(first, second), fleet.availableAmbulances());
        assertFalse(fleet.isAvailable(3));
    }

    @Test
    void aBusyAmbulanceBecomesFreeWhenTheClockReachesTheEndOfItsMission() {
        AmbulanceFleet fleet = new AmbulanceFleet(clock, List.of(first, second));
        fleet.markBusyUntil(1, START.plusSeconds(600));

        assertFalse(fleet.isAvailable(1));
        assertEquals(Optional.of(START.plusSeconds(600)), fleet.busyUntil(1));
        assertEquals(List.of(second), fleet.availableAmbulances());

        clock.advance(Duration.ofSeconds(599));
        assertFalse(fleet.isAvailable(1));

        clock.advance(Duration.ofSeconds(1));
        assertTrue(fleet.isAvailable(1));
        assertEquals(Optional.empty(), fleet.busyUntil(1));
    }

    @Test
    void placesAmbulancesAtEveryStation() {
        List<Station> stations = List.of(new Station(-1, "North", 33.59, -7.63, 4),
                new Station(-2, "South", 33.58, -7.62, 7));

        List<Ambulance> ambulances = AmbulanceFleet.ambulancesAt(stations, 2);

        assertEquals(List.of(new Ambulance(1, -1, 4, true), new Ambulance(2, -1, 4, true),
                new Ambulance(3, -2, 7, true), new Ambulance(4, -2, 7, true)), ambulances);
        assertThrows(IllegalArgumentException.class, () -> AmbulanceFleet.ambulancesAt(stations, -1));
    }

    @Test
    void rejectsDuplicateAndUnknownIds() {
        assertThrows(IllegalArgumentException.class,
                () -> new AmbulanceFleet(clock, List.of(first, new Ambulance(1, 11, 5, true))));
        AmbulanceFleet fleet = new AmbulanceFleet(clock, List.of(first));
        assertThrows(NoSuchElementException.class, () -> fleet.markBusyUntil(99, START));
    }
}
