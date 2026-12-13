package com.erp.dispatch;

import com.erp.algo.Dijkstra;
import com.erp.core.GraphOverlay;
import com.erp.core.PathFinder;
import com.erp.core.RoadGraph;
import com.erp.core.Route;
import com.erp.core.SearchObserver;

public record RecomputedRoutes(Route toPatient, Route toHospital) {

    public static RecomputedRoutes of(RoadGraph graph, GraphOverlay overlay, DispatchDecision decision) {
        PathFinder finder = new Dijkstra();
        int patient = decision.incident().nodeId();
        Route toPatient = finder.find(graph, overlay, decision.ambulance().nodeId(), patient, SearchObserver.NONE);
        Route toHospital = decision.hasHospital()
                ? finder.find(graph, overlay, patient, decision.hospital().nodeId(), SearchObserver.NONE)
                : null;
        return new RecomputedRoutes(toPatient, toHospital);
    }

    public boolean reachesPatient() {
        return toPatient.found();
    }
}
