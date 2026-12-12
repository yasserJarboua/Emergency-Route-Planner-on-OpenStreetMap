package com.erp.algo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.erp.core.GraphOverlay;
import com.erp.core.PathFinder;
import com.erp.core.RoadGraph;
import com.erp.core.Route;
import com.erp.core.SearchObserver;
import com.erp.overlay.ScenarioOverlay;
import com.erp.osm.GraphBuilder;
import com.erp.osm.OsmParser;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;
import org.junit.jupiter.api.Test;

/**
 * On the stored district, Dijkstra, A* and bidirectional Dijkstra must find the
 * same travel time for 200 random trips. The seed is fixed, so the 200 trips are
 * the same on every computer and on every build.
 */
class EquivalenceOn200PairsTest {

    static final long SEED = 42;
    static final int PAIRS = 200;

    @Test
    void allAlgorithmsAgreeOnTheDistrict() throws IOException {
        RoadGraph g = districtGraph();
        check(g, GraphOverlay.EMPTY);
    }

    @Test
    void allAlgorithmsAgreeWithClosuresAndSlowdowns() throws IOException {
        RoadGraph g = districtGraph();
        ScenarioOverlay overlay = new ScenarioOverlay();
        Random random = new Random(SEED + 1);
        for (int i = 0; i < g.edgeCount() / 50; i++) {
            overlay.close(random.nextInt(g.edgeCount()));
        }
        for (int i = 0; i < g.edgeCount() / 10; i++) {
            overlay.slowDown(random.nextInt(g.edgeCount()), 0.25 + 0.5 * random.nextDouble());
        }
        check(g, overlay);
    }

    private static void check(RoadGraph g, GraphOverlay overlay) {
        PathFinder dijkstra = new Dijkstra();
        PathFinder aStar = new AStar();
        PathFinder bidirectional = new BidirectionalDijkstra();
        Random random = new Random(SEED);
        for (int i = 0; i < PAIRS; i++) {
            int from = random.nextInt(g.nodeCount());
            int to = random.nextInt(g.nodeCount());
            Route expected = dijkstra.find(g, overlay, from, to, SearchObserver.NONE);
            String trip = "trip " + i + " (" + from + " -> " + to + ")";
            for (PathFinder other : new PathFinder[] {aStar, bidirectional}) {
                Route r = other.find(g, overlay, from, to, SearchObserver.NONE);
                assertEquals(expected.totalSeconds(), r.totalSeconds(), 1e-6,
                        other.getClass().getSimpleName() + " disagrees on " + trip);
                if (r.found()) {
                    DijkstraTest.assertRouteIsConnected(r, from, to);
                    assertTrue(r.edges().stream().noneMatch(overlay::isClosed), "closed street used on " + trip);
                }
            }
        }
    }

    private static RoadGraph districtGraph() throws IOException {
        try (InputStream input = Files.newInputStream(Path.of("data", "district.osm"))) {
            return GraphBuilder.build(OsmParser.parse(input));
        }
    }
}
