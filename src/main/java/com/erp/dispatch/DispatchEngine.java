package com.erp.dispatch;

import com.erp.algo.Dijkstra;
import com.erp.algo.MultiSourceDijkstra;
import com.erp.core.Ambulance;
import com.erp.core.GraphOverlay;
import com.erp.core.Hospital;
import com.erp.core.Incident;
import com.erp.core.PathFinder;
import com.erp.core.RoadGraph;
import com.erp.core.Route;
import com.erp.core.SearchObserver;

import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Chooses the available ambulance with the shortest travel time to the patient (never the closest in a straight
 * line), then the hospital with the shortest travel time from the patient, and marks the ambulance busy.
 *
 * <p>The ambulance is busy for: drive to patient + time on scene + drive to hospital + drive back to its base.
 * If the base cannot be reached under the current closures, the return drive is counted as zero.
 * Ties (several ambulances or hospitals on the same node) go to the lowest id.
 */
public final class DispatchEngine {
    private final RoadGraph graph;
    private final GraphOverlay overlay;
    private final AmbulanceFleet fleet;
    private final List<Hospital> hospitals;
    private final Duration timeOnScene;
    private final MultiSourceDijkstra multiSource = new MultiSourceDijkstra();
    private final PathFinder pathFinder = new Dijkstra();

    public DispatchEngine(RoadGraph graph, GraphOverlay overlay, AmbulanceFleet fleet,
                          List<Hospital> hospitals, Duration timeOnScene) {
        this.graph = Objects.requireNonNull(graph);
        this.overlay = Objects.requireNonNull(overlay);
        this.fleet = Objects.requireNonNull(fleet);
        this.hospitals = List.copyOf(hospitals);
        if (timeOnScene.isNegative()) {
            throw new IllegalArgumentException("Time on scene cannot be negative: " + timeOnScene);
        }
        this.timeOnScene = timeOnScene;
    }

    /** Dispatches an ambulance, or returns empty when no available ambulance can reach the patient. */
    public Optional<DispatchDecision> dispatch(Incident incident) {
        int patient = incident.nodeId();
        List<Ambulance> candidates = fleet.availableAmbulances();
        Set<Integer> candidateNodes = candidates.stream().map(Ambulance::nodeId)
                .collect(Collectors.toCollection(LinkedHashSet::new));

        Optional<MultiSourceDijkstra.Result> fastest = multiSource.find(graph, overlay, candidateNodes, patient);
        if (fastest.isEmpty()) {
            return Optional.empty();
        }
        int winningNode = fastest.get().sourceNode();
        Ambulance ambulance = candidates.stream()
                .filter(a -> a.nodeId() == winningNode)
                .min(Comparator.comparingLong(Ambulance::id))
                .orElseThrow();
        Route toPatient = fastest.get().route();

        Hospital hospital = null;
        Route toHospital = null;
        Set<Integer> hospitalNodes = hospitals.stream().map(Hospital::nodeId)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        Optional<MultiSourceDijkstra.Result> nearestHospital =
                multiSource.findNearestTarget(graph, overlay, patient, hospitalNodes);
        if (nearestHospital.isPresent()) {
            int hospitalNode = nearestHospital.get().targetNode();
            hospital = hospitals.stream()
                    .filter(h -> h.nodeId() == hospitalNode)
                    .min(Comparator.comparingLong(Hospital::id))
                    .orElseThrow();
            toHospital = nearestHospital.get().route();
        }

        int missionEnd = hospital != null ? hospital.nodeId() : patient;
        double returnSeconds = pathFinder.find(graph, overlay, missionEnd, ambulance.nodeId(), SearchObserver.NONE)
                .totalSeconds();
        if (Double.isInfinite(returnSeconds)) {
            returnSeconds = 0.0;
        }
        double busySeconds = toPatient.totalSeconds()
                + (toHospital != null ? toHospital.totalSeconds() : 0.0)
                + returnSeconds;

        Instant now = fleet.clock().now();
        Instant freeAt = now.plus(timeOnScene).plus(secondsToDuration(busySeconds));
        fleet.markBusyUntil(ambulance.id(), freeAt);
        return Optional.of(new DispatchDecision(incident, ambulance, toPatient, hospital, toHospital, now, freeAt));
    }

    private static Duration secondsToDuration(double seconds) {
        return Duration.ofMillis(Math.round(seconds * 1000.0));
    }
}
