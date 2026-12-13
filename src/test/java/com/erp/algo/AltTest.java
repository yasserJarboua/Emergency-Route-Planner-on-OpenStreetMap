package com.erp.algo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.erp.core.GraphOverlay;
import com.erp.core.RoadGraph;
import com.erp.core.Route;
import com.erp.core.SearchObserver;
import com.erp.osm.GraphBuilder;
import com.erp.osm.OsmParser;
import com.erp.testsupport.TestGraphs;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Random;
import org.junit.jupiter.api.Test;

class AltTest {

    @Test
    void sameAnswersAsTheHandDrawnGraphs() {
        RoadGraph grid = TestGraphs.smallGrid();
        RoadGraph trap = TestGraphs.oneWayTrap();
        RoadGraph river = TestGraphs.riverWithBridge();
        assertEquals(TestGraphs.Grid_0_8, Alt.forGraph(grid)
                .find(grid, GraphOverlay.EMPTY, 0, 8, SearchObserver.NONE).totalSeconds(), 1e-9);
        assertEquals(TestGraphs.A_to_patient_sec, Alt.forGraph(trap).find(trap, GraphOverlay.EMPTY,
                TestGraphs.Ambulance_A, TestGraphs.Patient, SearchObserver.NONE).totalSeconds(), 1e-9);
        assertEquals(TestGraphs.River_A_to_Patient, Alt.forGraph(river).find(river, GraphOverlay.EMPTY,
                TestGraphs.Ambulance_A_river, TestGraphs.River_patient, SearchObserver.NONE).totalSeconds(), 1e-9);
    }

    @Test
    void everyPairOfTheGridMatchesDijkstra() {
        RoadGraph g = TestGraphs.smallGrid();
        Alt alt = Alt.forGraph(g);
        Dijkstra dijkstra = new Dijkstra();
        for (int from = 0; from < g.nodeCount(); from++) {
            for (int to = 0; to < g.nodeCount(); to++) {
                Route a = alt.find(g, GraphOverlay.EMPTY, from, to, SearchObserver.NONE);
                Route d = dijkstra.find(g, GraphOverlay.EMPTY, from, to, SearchObserver.NONE);
                assertEquals(d.totalSeconds(), a.totalSeconds(), 1e-9);
                DijkstraTest.assertRouteIsConnected(a, from, to);
            }
        }
    }

    @Test
    void landmarksAreDistinctAndNoMoreThanTheNodes() throws IOException {
        Landmarks district = Landmarks.select(district(), 8);
        assertEquals(8, district.nodes().length);
        assertEquals(8, Arrays.stream(district.nodes()).distinct().count());
        assertTrue(Landmarks.select(TestGraphs.oneWayTrap(), 8).nodes().length <= 4);
    }

    @Test
    void theLandmarkBoundNeverOverestimatesTheTravelTime() throws IOException {
        RoadGraph g = district();
        Landmarks landmarks = Landmarks.select(g, 8);
        Dijkstra dijkstra = new Dijkstra();
        Random random = new Random(EquivalenceOn200PairsTest.SEED);
        for (int i = 0; i < EquivalenceOn200PairsTest.PAIRS; i++) {
            int from = random.nextInt(g.nodeCount());
            int to = random.nextInt(g.nodeCount());
            double exact = dijkstra.find(g, GraphOverlay.EMPTY, from, to, SearchObserver.NONE).totalSeconds();
            double bound = landmarks.lowerBound(from, to);
            assertTrue(bound >= 0 && bound <= exact + 1e-6, "bound " + bound + " above " + exact);
        }
    }

    @Test
    void theBoundIsUsefulOnTheDistrict() throws IOException {
        RoadGraph g = district();
        Landmarks landmarks = Landmarks.select(g, 8);
        Dijkstra dijkstra = new Dijkstra();
        Random random = new Random(EquivalenceOn200PairsTest.SEED);
        double bounds = 0;
        double exact = 0;
        for (int i = 0; i < EquivalenceOn200PairsTest.PAIRS; i++) {
            int from = random.nextInt(g.nodeCount());
            int to = random.nextInt(g.nodeCount());
            exact += dijkstra.find(g, GraphOverlay.EMPTY, from, to, SearchObserver.NONE).totalSeconds();
            bounds += landmarks.lowerBound(from, to);
        }
        assertTrue(bounds > 0.5 * exact, "landmark bounds cover only " + (100 * bounds / exact) + " %");
    }

    @Test
    void noPathAndSameNode() {
        RoadGraph river = TestGraphs.riverWithBridge();
        assertFalse(Alt.forGraph(river).find(river, DijkstraTest.bridgeClosed(), TestGraphs.Ambulance_A_river,
                TestGraphs.River_patient, SearchObserver.NONE).found());
        RoadGraph grid = TestGraphs.smallGrid();
        Route same = Alt.forGraph(grid).find(grid, GraphOverlay.EMPTY, 4, 4, SearchObserver.NONE);
        assertTrue(same.found());
        assertEquals(0.0, same.totalSeconds(), 1e-9);
    }

    @Test
    void refusesAGraphItsLandmarksWereNotComputedFor() {
        Alt alt = Alt.forGraph(TestGraphs.smallGrid());
        RoadGraph other = TestGraphs.smallGrid();
        assertThrows(IllegalArgumentException.class,
                () -> alt.find(other, GraphOverlay.EMPTY, 0, 8, SearchObserver.NONE));
    }

    static RoadGraph district() throws IOException {
        try (InputStream input = Files.newInputStream(Path.of("data", "district.osm"))) {
            return GraphBuilder.build(OsmParser.parse(input));
        }
    }
}
