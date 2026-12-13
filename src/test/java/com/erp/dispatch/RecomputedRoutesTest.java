package com.erp.dispatch;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.erp.core.Ambulance;
import com.erp.core.Edge;
import com.erp.core.GraphOverlay;
import com.erp.core.Hospital;
import com.erp.core.Incident;
import com.erp.core.RoadGraph;
import com.erp.overlay.ScenarioOverlay;
import com.erp.testsupport.TestGraphs;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class RecomputedRoutesTest {
    private static final Instant START = Instant.parse("2026-01-01T08:00:00Z");
    private static final int STATION = 0;
    private static final int PATIENT = 2;
    private static final int HOSPITAL = 8;

    private final RoadGraph grid = TestGraphs.smallGrid();
    private final ScenarioOverlay overlay = new ScenarioOverlay();

    @Test
    void withoutChangesTheRoutesAreTheSameAsAtDispatch() {
        DispatchDecision decision = dispatch(List.of(hospitalAt(HOSPITAL)));

        RecomputedRoutes routes = RecomputedRoutes.of(grid, overlay, decision);

        assertAll(
                () -> assertEquals(decision.toPatient().totalSeconds(), routes.toPatient().totalSeconds()),
                () -> assertEquals(decision.toHospital().totalSeconds(), routes.toHospital().totalSeconds()),
                () -> assertTrue(routes.reachesPatient()));
    }

    @Test
    void aClosedStreetOnTheRouteGivesALongerRouteThatAvoidsIt() {
        DispatchDecision decision = dispatch(List.of(hospitalAt(HOSPITAL)));
        Edge closed = edge(1, PATIENT);
        overlay.closeStreet(grid, closed);

        RecomputedRoutes routes = RecomputedRoutes.of(grid, overlay, decision);

        assertAll(
                () -> assertEquals(20.0, decision.toPatient().totalSeconds()),
                () -> assertEquals(40.0, routes.toPatient().totalSeconds()),
                () -> assertTrue(routes.toPatient().edges().stream().noneMatch(e -> e.id() == closed.id())),
                () -> assertEquals(20.0, routes.toHospital().totalSeconds()));
    }

    @Test
    void aPatientCutOffByClosuresCanNoLongerBeReached() {
        DispatchDecision decision = dispatch(List.of(hospitalAt(HOSPITAL)));
        overlay.closeStreet(grid, edge(1, PATIENT));
        overlay.closeStreet(grid, edge(PATIENT, 5));

        RecomputedRoutes routes = RecomputedRoutes.of(grid, overlay, decision);

        assertFalse(routes.reachesPatient());
    }

    @Test
    void withoutAHospitalOnlyTheRouteToThePatientIsRecomputed() {
        DispatchDecision decision = dispatch(List.of());

        RecomputedRoutes routes = RecomputedRoutes.of(grid, overlay, decision);

        assertAll(
                () -> assertTrue(routes.reachesPatient()),
                () -> assertNull(routes.toHospital()));
    }

    private DispatchDecision dispatch(List<Hospital> hospitals) {
        AmbulanceFleet fleet = new AmbulanceFleet(new SimulatedClock(START),
                List.of(new Ambulance(1, 10, STATION, true)));
        DispatchEngine engine = new DispatchEngine(grid, GraphOverlay.EMPTY, fleet, hospitals, Duration.ofMinutes(10));
        Incident incident = new Incident(1, 1, PATIENT, grid.lat(PATIENT), grid.lon(PATIENT), "", "Maarif", START);
        return engine.dispatch(incident).orElseThrow();
    }

    private Hospital hospitalAt(int node) {
        return new Hospital(5, "Hospital", grid.lat(node), grid.lon(node), node);
    }

    private Edge edge(int from, int to) {
        return grid.outgoing(from).stream().filter(e -> e.to() == to).findFirst().orElseThrow();
    }
}
