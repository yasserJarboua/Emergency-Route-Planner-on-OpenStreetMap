package com.erp.algo;

import com.erp.core.GraphOverlay;
import com.erp.core.PathFinder;
import com.erp.core.RoadGraph;
import com.erp.core.Route;
import com.erp.core.SearchObserver;
import com.erp.geo.Haversine;
import java.util.Objects;

public final class Alt implements PathFinder {
    public static final int DEFAULT_LANDMARKS = 8;

    private final Landmarks landmarks;

    public Alt(Landmarks landmarks) {
        this.landmarks = Objects.requireNonNull(landmarks);
    }

    public static Alt forGraph(RoadGraph graph) {
        return new Alt(Landmarks.select(graph, DEFAULT_LANDMARKS));
    }

    public Landmarks landmarks() {
        return landmarks;
    }

    @Override
    public Route find(RoadGraph g, GraphOverlay o, int from, int to, SearchObserver obs) {
        if (!landmarks.isFor(g)) {
            throw new IllegalArgumentException("These landmarks were computed for another road graph");
        }
        double goalLat = g.lat(to);
        double goalLon = g.lon(to);
        double maxSpeed = g.maxSpeedMps();
        return AStar.search(g, o, from, to, obs, node -> Math.max(landmarks.lowerBound(node, to),
                maxSpeed > 0 ? Haversine.meters(g.lat(node), g.lon(node), goalLat, goalLon) / maxSpeed : 0));
    }
}
