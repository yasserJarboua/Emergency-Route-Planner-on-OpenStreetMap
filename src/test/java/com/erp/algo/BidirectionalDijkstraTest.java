package com.erp.algo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.erp.core.GraphOverlay;
import com.erp.core.RoadGraph;
import com.erp.core.Route;
import com.erp.core.SearchObserver;
import com.erp.testsupport.TestGraphs;
import java.util.List;
import org.junit.jupiter.api.Test;

class BidirectionalDijkstraTest {

    private final BidirectionalDijkstra bidirectional = new BidirectionalDijkstra();
    private final Dijkstra dijkstra = new Dijkstra();

    @Test
    void everyPairOfEveryHandDrawnGraphMatchesDijkstra() {
        for (RoadGraph g : List.of(TestGraphs.smallGrid(), TestGraphs.oneWayTrap(), TestGraphs.riverWithBridge())) {
            for (int from = 0; from < g.nodeCount(); from++) {
                for (int to = 0; to < g.nodeCount(); to++) {
                    Route b = bidirectional.find(g, GraphOverlay.EMPTY, from, to, SearchObserver.NONE);
                    Route d = dijkstra.find(g, GraphOverlay.EMPTY, from, to, SearchObserver.NONE);
                    assertEquals(d.totalSeconds(), b.totalSeconds(), 1e-9);
                    if (b.found()) {
                        DijkstraTest.assertRouteIsConnected(b, from, to);
                    }
                }
            }
        }
    }

    @Test
    void respectsOneWayStreetsInTheBackwardSearch() {
        Route r = bidirectional.find(TestGraphs.oneWayTrap(), GraphOverlay.EMPTY,
                TestGraphs.Ambulance_A, TestGraphs.Patient, SearchObserver.NONE);
        assertEquals(TestGraphs.A_to_patient_sec, r.totalSeconds(), 1e-9);
    }

    @Test
    void theFirstMeetingNodeIsNotAlwaysOnTheBestRoute() {
        // 0 -> 1 -> 4 costs 5 + 5 = 10 through the middle node 1.
        // 0 -> 2 -> 3 -> 4 costs 3 + 3 + 3 = 9: better, but the searches meet at node 1 first.
        TestGraphs.Builder builder = new TestGraphs.Builder();
        for (int i = 0; i < 5; i++) {
            builder.node(i == 1 ? 0.0005 : 0, i * 0.0002);
        }
        builder.oneWay(0, 1, 5, "Top");
        builder.oneWay(1, 4, 5, "Top");
        builder.oneWay(0, 2, 3, "Bottom");
        builder.oneWay(2, 3, 3, "Bottom");
        builder.oneWay(3, 4, 3, "Bottom");
        RoadGraph g = builder.build();
        Route r = bidirectional.find(g, GraphOverlay.EMPTY, 0, 4, SearchObserver.NONE);
        assertEquals(9.0, r.totalSeconds(), 1e-9);
        assertEquals(3, r.edges().size());
    }

    @Test
    void noPathAndSameNode() {
        assertFalse(bidirectional.find(TestGraphs.riverWithBridge(), DijkstraTest.bridgeClosed(),
                TestGraphs.Ambulance_A_river, TestGraphs.River_patient, SearchObserver.NONE).found());
        Route same = bidirectional.find(TestGraphs.smallGrid(), GraphOverlay.EMPTY, 4, 4, SearchObserver.NONE);
        assertTrue(same.found());
        assertTrue(same.edges().isEmpty());
    }
}
