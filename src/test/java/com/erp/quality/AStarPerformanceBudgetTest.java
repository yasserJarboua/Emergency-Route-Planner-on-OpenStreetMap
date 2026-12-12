package com.erp.quality;

import com.erp.algo.AStar;
import com.erp.algo.Dijkstra;
import com.erp.core.GraphOverlay;
import com.erp.core.PathFinder;
import com.erp.core.RoadGraph;
import com.erp.core.Route;
import com.erp.core.SearchObserver;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AStarPerformanceBudgetTest {
    private static final long BUDGET_MS = Long.getLong("erp.astar.budgetMs", 50);
    private static final int QUERIES = 50;
    private static final long SEED = 42;

    @Test
    void everyAStarQueryStaysWithinTheBudgetAndMatchesDijkstra() throws IOException {
        RoadGraph graph = RoutingRegressionTest.loadDistrict();
        PathFinder aStar = new AStar();
        PathFinder dijkstra = new Dijkstra();
        Random random = new Random(SEED);
        for (int i = 0; i < 20; i++) {
            aStar.find(graph, GraphOverlay.EMPTY, random.nextInt(graph.nodeCount()),
                    random.nextInt(graph.nodeCount()), SearchObserver.NONE);
        }

        for (int i = 0; i < QUERIES; i++) {
            int from = random.nextInt(graph.nodeCount());
            int to = random.nextInt(graph.nodeCount());
            long start = System.nanoTime();
            Route route = aStar.find(graph, GraphOverlay.EMPTY, from, to, SearchObserver.NONE);
            double ms = (System.nanoTime() - start) / 1e6;
            assertTrue(ms <= BUDGET_MS, () -> String.format(
                    "A* query %d -> %d took %.1f ms, budget is %d ms", from, to, ms, BUDGET_MS));

            double expected = dijkstra.find(graph, GraphOverlay.EMPTY, from, to, SearchObserver.NONE).totalSeconds();
            assertEquals(expected, route.totalSeconds(), 1e-6, "A* and Dijkstra disagree on " + from + " -> " + to);
        }
    }
}
