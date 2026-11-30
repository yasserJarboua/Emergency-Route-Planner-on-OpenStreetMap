package com.erp.algo;

import com.erp.core.GraphOverlay;
import com.erp.core.RoadGraph;
import com.erp.core.Route;
import com.erp.core.SearchObserver;

import java.util.Collection;
import java.util.Optional;

public final class MultiSourceDijkstra {
    public record Result(int sourceNode, int targetNode, Route route) {}

    /** Many starts, one destination: which start (ambulance) reaches the destination first. */
    public Optional<Result> find(RoadGraph graph, GraphOverlay overlay, Collection<Integer> sourceNodes,
                                 int destination) {
        Route route = Dijkstra.findFromAny(graph, overlay, sourceNodes, destination, SearchObserver.NONE);
        if (Double.isInfinite(route.totalSeconds())) {
            return Optional.empty();
        }
        int source = route.edges().isEmpty() ? destination : route.edges().get(0).from();
        return Optional.of(new Result(source, destination, route));
    }

    /** One start, many destinations: which destination (hospital) the start reaches first. */
    public Optional<Result> findNearestTarget(RoadGraph graph, GraphOverlay overlay, int source,
                                              Collection<Integer> targetNodes) {
        Route route = Dijkstra.findToAny(graph, overlay, source, targetNodes, SearchObserver.NONE);
        if (Double.isInfinite(route.totalSeconds())) {
            return Optional.empty();
        }
        int target = route.edges().isEmpty() ? source : route.edges().get(route.edges().size() - 1).to();
        return Optional.of(new Result(source, target, route));
    }
}
