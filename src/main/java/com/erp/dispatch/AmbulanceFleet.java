package com.erp.dispatch;

import com.erp.core.Ambulance;
import com.erp.core.Station;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;

/**
 * The ambulances of an area and when each one is busy.
 * {@link Ambulance#available()} means "in service"; an ambulance in service is free unless it is on a mission
 * that ends after the current time of the {@link SimulatedClock}.
 */
public final class AmbulanceFleet {
    private final SimulatedClock clock;
    private final Map<Long, Ambulance> ambulances = new LinkedHashMap<>();
    private final Map<Long, Instant> busyUntil = new HashMap<>();

    public AmbulanceFleet(SimulatedClock clock, Collection<Ambulance> ambulances) {
        this.clock = Objects.requireNonNull(clock);
        for (Ambulance ambulance : ambulances) {
            if (this.ambulances.putIfAbsent(ambulance.id(), ambulance) != null) {
                throw new IllegalArgumentException("Duplicate ambulance id " + ambulance.id());
            }
        }
    }

    /** Places {@code perStation} ambulances, in service, at every station. Ambulance ids start at 1. */
    public static List<Ambulance> ambulancesAt(List<Station> stations, int perStation) {
        if (perStation < 0) {
            throw new IllegalArgumentException("Ambulances per station cannot be negative: " + perStation);
        }
        List<Ambulance> ambulances = new ArrayList<>();
        long nextId = 1;
        for (Station station : stations) {
            for (int i = 0; i < perStation; i++) {
                ambulances.add(new Ambulance(nextId++, station.id(), station.nodeId(), true));
            }
        }
        return List.copyOf(ambulances);
    }

    public SimulatedClock clock() {
        return clock;
    }

    public List<Ambulance> all() {
        return List.copyOf(ambulances.values());
    }

    public Ambulance get(long id) {
        Ambulance ambulance = ambulances.get(id);
        if (ambulance == null) {
            throw new NoSuchElementException("No ambulance with id " + id);
        }
        return ambulance;
    }

    public boolean isAvailable(long id) {
        return get(id).available() && busyUntil(id).isEmpty();
    }

    public List<Ambulance> availableAmbulances() {
        return ambulances.values().stream().filter(a -> isAvailable(a.id())).toList();
    }

    public void markBusyUntil(long id, Instant until) {
        get(id);
        busyUntil.put(id, Objects.requireNonNull(until));
    }

    /** The end of the current mission, or empty when the ambulance is not on a mission now. */
    public Optional<Instant> busyUntil(long id) {
        get(id);
        Instant until = busyUntil.get(id);
        if (until == null || !clock.now().isBefore(until)) {
            return Optional.empty();
        }
        return Optional.of(until);
    }
}
