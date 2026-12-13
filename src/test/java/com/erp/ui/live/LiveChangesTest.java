package com.erp.ui.live;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.erp.core.Ambulance;
import com.erp.core.Edge;
import com.erp.core.GraphOverlay;
import com.erp.core.Incident;
import com.erp.core.RoadGraph;
import com.erp.core.Scenario;
import com.erp.dispatch.AmbulanceFleet;
import com.erp.dispatch.DispatchDecision;
import com.erp.dispatch.DispatchEngine;
import com.erp.dispatch.SimulatedClock;
import com.erp.overlay.ScenarioOverlay;
import com.erp.testsupport.TestGraphs;
import com.erp.ui.dispatch.RouteLayer;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class LiveChangesTest {
    private static final Instant START = Instant.parse("2026-01-01T08:00:00Z");
    private static final int STATION = 0;
    private static final int PATIENT = 2;

    private final RoadGraph grid = TestGraphs.smallGrid();
    private final ScenarioOverlay overlay = new ScenarioOverlay();
    private final LiveChanges live = new LiveChanges(grid, overlay, new RouteLayer(grid), new RouteCompareLayer(grid),
            new CoverageTool(grid, overlay, new int[] {STATION}, new CoverageLayer(grid)));

    @Test
    void clickingAStreetClosesItAndClickingAgainReopensIt() {
        assertEquals(Optional.of("Closed Avenue 1-2."), clickBetween(1, 2));
        assertTrue(overlay.isClosed(edge(1, 2)));
        assertTrue(overlay.isClosed(edge(2, 1)));

        assertEquals(Optional.of("Reopened Avenue 1-2."), clickBetween(1, 2));
        assertTrue(overlay.isEmpty());
    }

    @Test
    void closingAStreetOnTheShownRouteGivesTheNewArrivalTime() {
        live.dispatch(() -> Optional.of(dispatch()));

        String message = clickBetween(1, PATIENT).orElseThrow();

        assertEquals("Closed Avenue 1-2.\nNew ETA to the patient: 0.7 min (was 0.3 min).", message);
    }

    @Test
    void cuttingThePatientOffIsReported() {
        live.dispatch(() -> Optional.of(dispatch()));
        clickBetween(1, PATIENT);

        String message = clickBetween(PATIENT, 5).orElseThrow();

        assertTrue(message.endsWith("The ambulance can no longer reach the patient."), message);
    }

    @Test
    void rushHourSlowsEveryStreetInsideTheCircle() {
        String message = live.rushHour(grid.lat(4), grid.lon(4));

        assertEquals("Rush hour: 24 road segments slowed down.", message);
        assertEquals(0.4, overlay.speedFactor(edge(0, 1)), 1e-9);
    }

    @Test
    void loadingAScenarioAppliesItsClosuresAndSlowdowns() {
        Scenario saved = new Scenario(1, 1, "Works on Avenue 1-2", Set.of(edge(1, 2).id()),
                Map.of(edge(0, 3).id(), 0.5));

        String message = live.load(saved);

        assertEquals("Loaded Works on Avenue 1-2: 1 closed and 1 slowed road segments.", message);
        assertTrue(overlay.isClosed(edge(1, 2)));
    }

    @Test
    void clearingRemovesEveryClosureAndSlowdown() {
        clickBetween(1, 2);
        live.rushHour(grid.lat(4), grid.lon(4));

        assertEquals("All streets are open at normal speed.", live.clear());
        assertTrue(overlay.isEmpty());
        assertFalse(overlay.isClosed(edge(1, 2)));
    }

    @Test
    void undoTakesBackOnlyTheLastChange() {
        clickBetween(1, 2);
        live.rushHour(grid.lat(4), grid.lon(4));

        assertEquals(Optional.of("Undone: 24 road segments slowed down."), live.undo());
        assertEquals(1.0, overlay.speedFactor(edge(0, 1)), 1e-9);
        assertTrue(overlay.isClosed(edge(1, 2)));

        assertEquals(Optional.of("Undone: Closed Avenue 1-2."), live.undo());
        assertTrue(overlay.isEmpty());
        assertFalse(live.canUndo());
    }

    @Test
    void undoingAClearGivesTheNewArrivalTimeAgain() {
        live.dispatch(() -> Optional.of(dispatch()));
        clickBetween(1, PATIENT);
        live.clear();

        String message = live.undo().orElseThrow();

        assertEquals("Undone: Cleared every closure and slowdown.\nNew ETA to the patient: 0.7 min (was 0.3 min).",
                message);
        assertTrue(overlay.isClosed(edge(1, PATIENT)));
    }

    @Test
    void thereIsNothingToUndoBeforeTheFirstChange() {
        assertFalse(live.canUndo());
        assertEquals(Optional.empty(), live.undo());
    }

    private Optional<String> clickBetween(int a, int b) {
        return live.toggleStreet((grid.lat(a) + grid.lat(b)) / 2, (grid.lon(a) + grid.lon(b)) / 2);
    }

    private DispatchDecision dispatch() {
        AmbulanceFleet fleet = new AmbulanceFleet(new SimulatedClock(START),
                List.of(new Ambulance(1, 10, STATION, true)));
        DispatchEngine engine = new DispatchEngine(grid, GraphOverlay.EMPTY, fleet, List.of(), Duration.ofMinutes(10));
        Incident incident = new Incident(1, 1, PATIENT, grid.lat(PATIENT), grid.lon(PATIENT), "", "Maarif", START);
        return engine.dispatch(incident).orElseThrow();
    }

    private Edge edge(int from, int to) {
        return grid.outgoing(from).stream().filter(e -> e.to() == to).findFirst().orElseThrow();
    }
}
