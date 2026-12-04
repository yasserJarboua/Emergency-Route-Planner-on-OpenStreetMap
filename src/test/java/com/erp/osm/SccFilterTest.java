package com.erp.osm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.erp.algo.Dijkstra;
import com.erp.core.Edge;
import com.erp.core.GraphOverlay;
import com.erp.core.Route;
import com.erp.core.SearchObserver;
import com.erp.testsupport.TestGraphs;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import org.junit.jupiter.api.Test;

class SccFilterTest {

    @Test
    void aStronglyConnectedGraphIsKeptWhole() {
        InMemoryRoadGraph g = SccFilter.largestComponent(TestGraphs.smallGrid());
        assertEquals(9, g.nodeCount());
        assertEquals(24, g.edgeCount());
    }

    @Test
    void aOneWayDeadEndIsRemoved() {
        // 0 <-> 1 <-> 2, and 2 -> 3 one-way: from 3 nobody comes back.
        TestGraphs.Builder builder = new TestGraphs.Builder();
        for (int i = 0; i < 4; i++) {
            builder.node(0, i * 0.001);
        }
        builder.twoWay(0, 1, 10, "A");
        builder.twoWay(1, 2, 10, "A");
        builder.oneWay(2, 3, 10, "Trap");
        InMemoryRoadGraph kept = SccFilter.largestComponent(builder.build());
        assertEquals(3, kept.nodeCount());
        assertEquals(4, kept.edgeCount());
    }

    @Test
    void theLargerOfTwoSeparateNetworksIsKept() {
        TestGraphs.Builder builder = new TestGraphs.Builder();
        for (int i = 0; i < 5; i++) {
            builder.node(0, i * 0.001);
        }
        builder.twoWay(0, 1, 10, "Small");
        builder.twoWay(2, 3, 10, "Big");
        builder.twoWay(3, 4, 10, "Big");
        InMemoryRoadGraph kept = SccFilter.largestComponent(builder.build());
        assertEquals(3, kept.nodeCount());
        assertEquals("Big", kept.outgoing(0).get(0).streetName());
    }

    @Test
    void edgeIdsAreRenumberedWithoutGaps() throws IOException {
        InMemoryRoadGraph g = districtGraph();
        for (int i = 0; i < g.edgeCount(); i++) {
            assertEquals(i, g.edges().get(i).id());
        }
    }

    @Test
    void inTheDistrictEveryNodeCanReachEveryOther() throws IOException {
        InMemoryRoadGraph g = districtGraph();
        assertTrue(g.nodeCount() > 100, "the district should have more than 100 nodes");
        assertAllNodesReachable(g, false);
        assertAllNodesReachable(g, true);

        Route route = new Dijkstra().find(g, GraphOverlay.EMPTY, 0, g.nodeCount() - 1, SearchObserver.NONE);
        assertTrue(Double.isFinite(route.totalSeconds()));
        int at = 0;
        double seconds = 0;
        for (Edge edge : route.edges()) {
            assertEquals(at, edge.from(), "route edges must connect");
            at = edge.to();
            seconds += edge.seconds();
        }
        assertEquals(g.nodeCount() - 1, at);
        assertEquals(seconds, route.totalSeconds(), 1e-6);
    }

    @Test
    void emptyGraphStaysEmpty() throws IOException {
        InMemoryRoadGraph graph = GraphBuilder.build(OsmParserTest.parse("<osm/>"));
        assertEquals(0, graph.nodeCount());
        assertEquals(0, graph.edgeCount());
    }

    private static InMemoryRoadGraph districtGraph() throws IOException {
        try (InputStream input = Files.newInputStream(Path.of("data", "district.osm"))) {
            return GraphBuilder.build(OsmParser.parse(input));
        }
    }

    private static void assertAllNodesReachable(InMemoryRoadGraph graph, boolean backward) {
        boolean[] seen = new boolean[graph.nodeCount()];
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        seen[0] = true;
        queue.add(0);
        while (!queue.isEmpty()) {
            int node = queue.remove();
            for (Edge edge : backward ? graph.incoming(node) : graph.outgoing(node)) {
                int next = backward ? edge.from() : edge.to();
                if (!seen[next]) {
                    seen[next] = true;
                    queue.add(next);
                }
            }
        }
        for (int node = 0; node < graph.nodeCount(); node++) {
            assertTrue(seen[node], "node " + node + " is unreachable; backward=" + backward);
        }
    }
}
