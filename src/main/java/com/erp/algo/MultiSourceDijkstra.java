package com.erp.algo;

import com.erp.core.GraphOverlay;
import com.erp.core.RoadGraph;
import com.erp.core.Route;
import com.erp.core.SearchObserver;

import java.util.Collection;
import java.util.Optional;

public final class MultiSourceDijkstra {
    public record Result(int sourceNode, Route route) {}

    
    public Optional<Result> find(RoadGraph graph, GraphOverlay overlay, Collection<Integer> sourceNodes,
                                 int destination) {
        Route route = Dijkstra.findFromAny(graph, overlay, sourceNodes, destination, SearchObserver.NONE);
        if (Double.isInfinite(route.totalSeconds())) {
            return Optional.empty();
        }
        int source = route.edges().isEmpty() ? destination : route.edges().get(0).from();
        return Optional.of(new Result(source, route));
    }
}
