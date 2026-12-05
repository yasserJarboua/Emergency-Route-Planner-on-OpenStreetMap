package com.erp.algo;

import com.erp.core.Edge;
import com.erp.core.GraphOverlay;
import com.erp.core.RoadGraph;
import com.erp.core.Route;
import com.erp.core.SearchObserver;
import com.erp.overlay.ScenarioOverlay;
import com.erp.testsupport.TestGraphs;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DijkstraTreeTest {
    private static final double INF = Double.POSITIVE_INFINITY;

    @Test
    void treeSettlesOnlyTheNodesWithinTheTimeLimit() {
        Dijkstra.Tree tree = Dijkstra.tree(TestGraphs.smallGrid(), GraphOverlay.EMPTY, new int[] {0}, 20, false);

        assertArrayEquals(new double[] {0, 10, 20, 10, 20, INF, 20, INF, INF}, tree.seconds());
        assertArrayEquals(new int[] {0, 0, 0, 0, 0, -1, 0, -1, -1}, tree.origin());
        assertEquals(6, tree.visitedNodes());
    }

    @Test
    void treeRemembersWhichSourceReachesEachNodeFirst() {
        Dijkstra.Tree tree = Dijkstra.tree(TestGraphs.smallGrid(), GraphOverlay.EMPTY, new int[] {0, 8}, INF, false);

        assertEquals(0, tree.origin()[1]);
        assertEquals(8, tree.origin()[7]);
        assertEquals(10.0, tree.seconds()[7]);
        assertEquals(9, tree.visitedNodes());
    }

    @Test
    void reverseTreeGivesTheTimeToReachTheSourceOnOneWayStreets() {
        RoadGraph graph = TestGraphs.oneWayTrap();

        Dijkstra.Tree towardsPatient = Dijkstra.tree(graph, GraphOverlay.EMPTY,
                new int[] {TestGraphs.Patient}, INF, true);
        Dijkstra.Tree fromPatient = Dijkstra.tree(graph, GraphOverlay.EMPTY,
                new int[] {TestGraphs.Patient}, INF, false);

        assertEquals(TestGraphs.A_to_patient_sec, towardsPatient.seconds()[TestGraphs.Ambulance_A]);
        assertEquals(TestGraphs.B_to_patient_sec, towardsPatient.seconds()[TestGraphs.Ambulance_B]);
        assertEquals(10.0, fromPatient.seconds()[TestGraphs.Ambulance_A]);
    }

    @Test
    void treeNeverCrossesAClosedStreetAndAppliesSlowdowns() {
        RoadGraph graph = TestGraphs.oneWayTrap();
        ScenarioOverlay overlay = new ScenarioOverlay();
        overlay.close(graph.outgoing(TestGraphs.Patient).get(0).id());          // 0 -> 1 closed
        overlay.slowDown(graph.outgoing(TestGraphs.Patient).get(1).id(), 0.5);  // 0 -> 2 twice as slow

        Dijkstra.Tree tree = Dijkstra.tree(graph, overlay, new int[] {TestGraphs.Patient}, INF, false);

        assertEquals(INF, tree.seconds()[TestGraphs.Ambulance_A]);
        assertEquals(-1, tree.origin()[TestGraphs.Ambulance_A]);
        assertEquals(120.0, tree.seconds()[TestGraphs.Ambulance_B]);
    }

    @Test
    void backtrackRebuildsTheRouteAndItsTimeUnderTheOverlay() {
        RoadGraph graph = TestGraphs.smallGrid();
        Route found = new Dijkstra().find(graph, GraphOverlay.EMPTY, 0, 8, SearchObserver.NONE);
        Edge[] parent = new Edge[graph.nodeCount()];
        for (Edge edge : found.edges()) {
            parent[edge.to()] = edge;
        }
        ScenarioOverlay slower = new ScenarioOverlay();
        slower.slowDown(found.edges().get(0).id(), 0.5);

        Route rebuilt = Dijkstra.backtrack(parent, 0, 8, slower, 7);

        assertEquals(found.edges(), rebuilt.edges());
        assertEquals(TestGraphs.Grid_0_8 + 10.0, rebuilt.totalSeconds());
        assertEquals(7, rebuilt.visitedNodes());
    }

    @Test
    void backtrackFromANodeToItselfIsEmptyAndUnreachedNodesAreRejected() {
        Edge[] parent = new Edge[9];

        Route same = Dijkstra.backtrack(parent, 4, 4, GraphOverlay.EMPTY, 1);

        assertTrue(same.edges().isEmpty());
        assertEquals(0.0, same.totalSeconds());
        assertThrows(IllegalArgumentException.class, () -> Dijkstra.backtrack(parent, 0, 8, GraphOverlay.EMPTY, 1));
    }

    @Test
    void travelSecondsIsInfiniteForAClosedEdge() {
        RoadGraph graph = TestGraphs.smallGrid();
        Edge edge = graph.outgoing(0).get(0);
        ScenarioOverlay overlay = new ScenarioOverlay();

        assertEquals(10.0, Dijkstra.travelSeconds(overlay, edge));
        overlay.close(edge.id());
        assertEquals(INF, Dijkstra.travelSeconds(overlay, edge));
    }
}
