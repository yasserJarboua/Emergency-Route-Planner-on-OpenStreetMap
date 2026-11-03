package com.erp.core;

// PathFinder.java
public interface PathFinder {
    Route find(RoadGraph g, GraphOverlay o, int from, int to, SearchObserver obs);
}
