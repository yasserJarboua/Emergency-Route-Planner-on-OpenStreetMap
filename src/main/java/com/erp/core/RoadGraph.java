package com.erp.core;

// RoadGraph.java

import java.util.List;

public interface RoadGraph {
    int nodeCount();
    double lat(int node);
    double lon(int node);
    List<Edge> outgoing(int node);
    int nearestNode(double lat, double lon);
}

