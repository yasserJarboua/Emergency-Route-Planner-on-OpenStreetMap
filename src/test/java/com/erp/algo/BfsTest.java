package com.erp.algo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.erp.core.GraphOverlay;
import com.erp.core.RoadGraph;
import com.erp.core.Route;
import com.erp.core.SearchObserver;
import com.erp.testsupport.TestGraphs;
import org.junit.jupiter.api.Test;

class BfsTest {

    private final Bfs bfs = new Bfs();

    @Test
    void findsTheFewestSegmentsEvenWhenTheyAreSlow() {
        // 0 -> 3 directly: 1 slow segment (100 s).  0 -> 1 -> 2 -> 3: 3 fast segments (30 s).
        TestGraphs.Builder builder = new TestGraphs.Builder();
        for (int i = 0; i < 4; i++) {
            builder.node(i == 1 || i == 2 ? 0.001 : 0, i * 0.001);
        }
        builder.oneWay(0, 3, 100, "Direct");
        builder.oneWay(0, 1, 10, "Fast");
        builder.oneWay(1, 2, 10, "Fast");
        builder.oneWay(2, 3, 10, "Fast");
        RoadGraph g = builder.build();
        Route byBfs = bfs.find(g, GraphOverlay.EMPTY, 0, 3, SearchObserver.NONE);
        Route byDijkstra = new Dijkstra().find(g, GraphOverlay.EMPTY, 0, 3, SearchObserver.NONE);
        assertEquals(1, byBfs.edges().size());
        assertEquals(100.0, byBfs.totalSeconds(), 1e-9);
        assertEquals(3, byDijkstra.edges().size());
        assertEquals(30.0, byDijkstra.totalSeconds(), 1e-9);
    }

    @Test
    void gridCornerToCornerIsFourSegments() {
        Route r = bfs.find(TestGraphs.smallGrid(), GraphOverlay.EMPTY, 0, 8, SearchObserver.NONE);
        assertEquals(4, r.edges().size());
        DijkstraTest.assertRouteIsConnected(r, 0, 8);
    }

    @Test
    void oneWayTrapNeedsTheTwoSegmentDetour() {
        Route r = bfs.find(TestGraphs.oneWayTrap(), GraphOverlay.EMPTY,
                TestGraphs.Ambulance_A, TestGraphs.Patient, SearchObserver.NONE);
        assertEquals(2, r.edges().size());
        DijkstraTest.assertRouteIsConnected(r, TestGraphs.Ambulance_A, TestGraphs.Patient);
    }

    @Test
    void closedStreetIsNotUsedAndNoPathIsNotFound() {
        Route r = bfs.find(TestGraphs.riverWithBridge(), DijkstraTest.bridgeClosed(),
                TestGraphs.Ambulance_A_river, TestGraphs.River_patient, SearchObserver.NONE);
        assertFalse(r.found());
        assertTrue(bfs.find(TestGraphs.smallGrid(), GraphOverlay.EMPTY, 3, 3, SearchObserver.NONE).edges().isEmpty());
    }
}
