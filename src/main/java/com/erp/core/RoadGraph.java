package com.erp.core;

// RoadGraph.java

import java.util.ArrayList;
import java.util.List;

public interface RoadGraph {
    int nodeCount();
    double lat(int node);
    double lon(int node);
    List<Edge> outgoing(int node);
    int nearestNode(double lat, double lon);

    /** Defaults keep existing graph implementations compatible; real graphs can cache these values. */
    default int edgeCount() {
        int count = 0;
        for (int node = 0; node < nodeCount(); node++) {
            count += outgoing(node).size();
        }
        return count;
    }

    /** Edges arriving at a node, retaining their original direction and ids. */
    default List<Edge> incoming(int node) {
        List<Edge> edges = new ArrayList<>();
        for (int from = 0; from < nodeCount(); from++) {
            for (Edge edge : outgoing(from)) {
                if (edge.to() == node) {
                    edges.add(edge);
                }
            }
        }
        return List.copyOf(edges);
    }

    /** Highest edge speed in metres per second, or zero when there are no edges. */
    default double maxSpeedMps() {
        double maximum = 0;
        for (int node = 0; node < nodeCount(); node++) {
            for (Edge edge : outgoing(node)) {
                maximum = Math.max(maximum, edge.meters() / edge.seconds());
            }
        }
        return maximum;
    }
}

