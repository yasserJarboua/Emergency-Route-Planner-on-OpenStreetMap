package com.erp.ui.live;

import com.erp.core.Edge;
import com.erp.core.RoadGraph;
import com.erp.core.Scenario;
import com.erp.dispatch.DispatchDecision;
import com.erp.dispatch.RecomputedRoutes;
import com.erp.overlay.ChangeHistory;
import com.erp.overlay.ClearChanges;
import com.erp.overlay.LoadScenario;
import com.erp.overlay.ScenarioOverlay;
import com.erp.overlay.SlowDown;
import com.erp.overlay.ToggleStreet;
import com.erp.ui.dispatch.DispatchPanel;
import com.erp.ui.dispatch.RouteLayer;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

public final class LiveChanges {
    private static final double RUSH_HOUR_RADIUS_METERS = 500;
    private static final double RUSH_HOUR_SPEED_FACTOR = 0.4;

    private final RoadGraph graph;
    private final ScenarioOverlay overlay;
    private final RouteLayer routes;
    private final RouteCompareLayer compare;
    private final CoverageTool coverage;
    private final ChangeHistory history = new ChangeHistory();
    private DispatchDecision last;

    public LiveChanges(RoadGraph graph, ScenarioOverlay overlay, RouteLayer routes, RouteCompareLayer compare,
                       CoverageTool coverage) {
        this.graph = graph;
        this.overlay = overlay;
        this.routes = routes;
        this.compare = compare;
        this.coverage = coverage;
    }

    public void dispatch(Supplier<Optional<DispatchDecision>> dispatcher) {
        compare.clear();
        last = dispatcher.get().orElse(null);
    }

    public Optional<String> toggleStreet(double lat, double lon) {
        Edge edge = ClosureTool.nearestEdge(graph, lat, lon);
        if (edge == null) {
            return Optional.empty();
        }
        return Optional.of(changed(history.run(new ToggleStreet(overlay, graph, edge)).description()));
    }

    public String rushHour(double lat, double lon) {
        List<Edge> area = RushHourTool.edgesAround(graph, lat, lon, RUSH_HOUR_RADIUS_METERS);
        return changed("Rush hour: " + history.run(new SlowDown(overlay, area, RUSH_HOUR_SPEED_FACTOR)).description());
    }

    public String load(Scenario scenario) {
        return changed(history.run(new LoadScenario(overlay, scenario)).description());
    }

    public Optional<String> undo() {
        return history.undo().map(change -> changed("Undone: " + change.description()));
    }

    public boolean canUndo() {
        return history.canUndo();
    }

    public String clear() {
        history.run(new ClearChanges(overlay));
        compare.clear();
        if (last != null) {
            routes.show(last);
        }
        coverage.refreshIfShown();
        return "All streets are open at normal speed.";
    }

    private String changed(String message) {
        String text = message;
        if (last != null) {
            text = text + "\n" + showRecomputedRoutes(last);
        }
        coverage.refreshIfShown();
        return text;
    }

    private String showRecomputedRoutes(DispatchDecision decision) {
        RecomputedRoutes now = RecomputedRoutes.of(graph, overlay, decision);
        routes.showIncident(decision.incident().lat(), decision.incident().lon());
        compare.showOld(Arrays.asList(decision.toPatient(), decision.toHospital()));
        compare.showNew(Arrays.asList(now.toPatient(), now.toHospital()));
        if (!now.reachesPatient()) {
            return "The ambulance can no longer reach the patient.";
        }
        return "New ETA to the patient: " + DispatchPanel.minutes(now.toPatient().totalSeconds())
                + " (was " + DispatchPanel.minutes(decision.responseSeconds()) + ").";
    }
}
