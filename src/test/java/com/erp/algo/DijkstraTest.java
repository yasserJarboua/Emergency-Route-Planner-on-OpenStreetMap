package com.erp.algo;

import com.erp.core.Edge;
import com.erp.core.GraphOverlay;
import com.erp.core.RoadGraph;
import com.erp.core.Route;
import com.erp.core.SearchObserver;
import com.erp.testsupport.TestGraphs;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DijkstraTest {
    private final Dijkstra dijkstra = new Dijkstra();

    @Test
    void crossesTheGridInFourConnectedEdges() {
        Route route = dijkstra.find(TestGraphs.smallGrid(), GraphOverlay.EMPTY, 0, 8, SearchObserver.NONE);

        assertEquals(TestGraphs.Grid_0_8, route.totalSeconds());
        assertEquals(4, route.edges().size());
        int node = 0;
        for (Edge edge : route.edges()) {
            assertEquals(node, edge.from());
            node = edge.to();
        }
        assertEquals(8, node);
    }

    @Test
    void respectsTheDirectionOfTheOneWayStreet() {
        RoadGraph graph = TestGraphs.oneWayTrap();
        Route outward = dijkstra.find(graph, GraphOverlay.EMPTY, 0, 1, SearchObserver.NONE);
        Route returning = dijkstra.find(graph, GraphOverlay.EMPTY, 1, 0, SearchObserver.NONE);

        assertEquals(10.0, outward.totalSeconds());
        assertEquals(TestGraphs.A_to_patient_sec, returning.totalSeconds());
        assertEquals(List.of(3, 0), returning.edges().stream().map(Edge::to).toList());
    }

    @Test
    void takesTheDetourAroundAClosedGridEdge() {
        RoadGraph graph = TestGraphs.smallGrid();
        Edge direct = dijkstra.find(graph, GraphOverlay.EMPTY, 0, 1, SearchObserver.NONE).edges().get(0);
        GraphOverlay closure = new RoadCondition(direct, true, 1.0);

        Route route = dijkstra.find(graph, closure, 0, 1, SearchObserver.NONE);

        assertEquals(30.0, route.totalSeconds());
        assertEquals(List.of(3, 4, 1), route.edges().stream().map(Edge::to).toList());
    }

    @Test
    void halfSpeedDoublesOnlyTheAffectedRoadTime() {
        RoadGraph graph = TestGraphs.oneWayTrap();
        Edge lastRoad = graph.outgoing(3).get(0);
        GraphOverlay slowdown = new RoadCondition(lastRoad, false, 0.5);

        Route route = dijkstra.find(graph, slowdown, 1, 0, SearchObserver.NONE);

        assertEquals(120.0 + 2 * 180.0, route.totalSeconds());
    }

    @Test
    void returnsZeroSecondsWhenAlreadyAtTheDestination() {
        Route route = dijkstra.find(TestGraphs.smallGrid(), GraphOverlay.EMPTY, 4, 4, SearchObserver.NONE);

        assertEquals(0.0, route.totalSeconds());
        assertTrue(route.edges().isEmpty());
        assertEquals(1, route.visitedNodes());
    }

    @Test
    void returnsInfiniteTimeWhenTheOnlyExitIsClosed() {
        RoadGraph graph = TestGraphs.oneWayTrap();
        GraphOverlay closure = new RoadCondition(graph.outgoing(1).get(0), true, 1.0);

        Route route = dijkstra.find(graph, closure, 1, 0, SearchObserver.NONE);

        assertEquals(Double.POSITIVE_INFINITY, route.totalSeconds());
        assertTrue(route.edges().isEmpty());
        assertEquals(1, route.visitedNodes());
    }

    @Test
    void reportsSettledTimesAndFrontierSizeWhenAFasterPathIsDiscovered() {
        TestGraphs.Builder builder = new TestGraphs.Builder();
        int station = builder.node(0, 0);
        int junction = builder.node(0, 0.001);
        int bridge = builder.node(0, 0.002);
        int patient = builder.node(0, 0.003);
        builder.oneWay(station, bridge, 10, "Direct");
        builder.oneWay(station, junction, 2, "First");
        builder.oneWay(junction, bridge, 3, "Shortcut");
        builder.oneWay(bridge, patient, 12, "Last");
        RecordingObserver observer = new RecordingObserver();

        Route route = dijkstra.find(builder.build(), GraphOverlay.EMPTY, station, patient, observer);

        assertEquals(17.0, route.totalSeconds());
        assertEquals(List.of(junction, bridge, patient), route.edges().stream().map(Edge::to).toList());
        assertEquals(List.of(station, junction, bridge, patient), observer.visits);
        assertEquals(List.of(0.0, 2.0, 5.0, 17.0), observer.times);
        assertEquals(observer.visits.size(), route.visitedNodes());
        assertEquals(List.of("Direct", "First", "Shortcut", "Last"), observer.relaxedRoads);
        assertEquals(List.of(1, 0, 1, 2, 1, 0, 1, 0), observer.frontierSizes);
    }

    static GraphOverlay bridgeClosed() {
        return new GraphOverlay() {
            public boolean isClosed(Edge e) {
                return (e.from() == TestGraphs.River_bridge_1 && e.to() == TestGraphs.River_bridge_2)
                        || (e.from() == TestGraphs.River_bridge_2 && e.to() == TestGraphs.River_bridge_1);
            }
            public double speedFactor(Edge e) { return 1.0; }
        };
    }

    /** Each edge must start where the previous one ended. */
    static void assertRouteIsConnected(Route r, int from, int to) {
        int at = from;
        for (Edge e : r.edges()) {
            assertEquals(at, e.from());
            at = e.to();
        }
        assertEquals(to, at);
    }

    private record RoadCondition(Edge road, boolean closed, double factor) implements GraphOverlay {
        @Override
        public boolean isClosed(Edge edge) {
            return closed && road.id() == edge.id();
        }

        @Override
        public double speedFactor(Edge edge) {
            return road.id() == edge.id() ? factor : 1.0;
        }
    }

    private static final class RecordingObserver implements SearchObserver {
        final List<Integer> visits = new ArrayList<>();
        final List<Double> times = new ArrayList<>();
        final List<String> relaxedRoads = new ArrayList<>();
        final List<Integer> frontierSizes = new ArrayList<>();

        @Override
        public void nodeVisited(int node, double seconds) {
            visits.add(node);
            times.add(seconds);
        }

        @Override
        public void edgeRelaxed(Edge edge) {
            relaxedRoads.add(edge.streetName());
        }

        @Override
        public void frontierChanged(int size) {
            frontierSizes.add(size);
        }
    }
}
