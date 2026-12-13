package com.erp.overlay;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import com.erp.algo.AStar;
import com.erp.algo.Bfs;
import com.erp.algo.BidirectionalDijkstra;
import com.erp.algo.Dijkstra;
import com.erp.core.Edge;
import com.erp.core.GraphOverlay;
import com.erp.core.PathFinder;
import com.erp.core.RoadGraph;
import com.erp.core.Route;
import com.erp.core.Scenario;
import com.erp.core.SearchObserver;
import com.erp.osm.GraphBuilder;
import com.erp.osm.OsmParser;
import com.erp.testsupport.TestGraphs;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class ScenarioOverlayTest{
    private static final List<PathFinder> ALL = List.of(new Dijkstra(),new AStar(),new BidirectionalDijkstra(), new Bfs());
    @Test
    void closedStreetIsNeverUsed(){
        RoadGraph g = TestGraphs.smallGrid();
        for (PathFinder finder : ALL){
            ScenarioOverlay overlay = new ScenarioOverlay();
            Route before = finder.find(g, overlay,0,2,SearchObserver.NONE);
            Edge onRoute = before.edges().get(1);
            overlay.closeStreet(g, onRoute);
            Route after = finder.find(g, overlay,0,2,SearchObserver.NONE);
            assertTrue(after.found());
            assertFalse(after.edges().contains(onRoute), finder.getClass().getSimpleName() + " used a closed street");
            assertTrue(after.edges().stream().noneMatch(overlay::isClosed));
            assertTrue(after.totalSeconds() > before.totalSeconds());
        }
    }
    @Test
    void closedStreetIsNeverUsedOnTheDistrict() throws IOException{
        RoadGraph g=district();
        Random random=new Random(3);
        Dijkstra dijkstra=new Dijkstra();
        for (int i=0;i<30;i++){
            int from=random.nextInt(g.nodeCount());
            int to=random.nextInt(g.nodeCount());
            ScenarioOverlay overlay = new ScenarioOverlay();
            Route before = dijkstra.find(g, overlay, from, to, SearchObserver.NONE);
            if (before.edges().isEmpty()){
                continue;
            }
            Edge middle = before.edges().get(before.edges().size()/2);
            overlay.closeStreet(g, middle);
            for (PathFinder finder : ALL){
                Route after = finder.find(g, overlay, from, to, SearchObserver.NONE);
                assertTrue(after.edges().stream().noneMatch(overlay::isClosed));
            }
            assertTrue(dijkstra.find(g, overlay, from, to, SearchObserver.NONE).totalSeconds() >= before.totalSeconds()-1e-9);
        }
    }
    @Test
    void closingAStreetClosesBothDirectionsAndReopeningRestoresIt(){
        RoadGraph g=TestGraphs.riverWithBridge();
        Edge bridge=g.outgoing(TestGraphs.River_bridge_1).stream().filter(e -> e.to() == TestGraphs.River_bridge_2).findFirst().orElseThrow();
        ScenarioOverlay overlay=new ScenarioOverlay();
        overlay.closeStreet(g, bridge);
        assertTrue(overlay.isClosed(bridge));
        assertTrue(overlay.isClosed(ScenarioOverlay.reverseOf(g, bridge)));
        assertFalse(new Dijkstra().find(g, overlay, TestGraphs.Ambulance_A_river, TestGraphs.River_patient, SearchObserver.NONE).found());
        overlay.openStreet(g, bridge);
        assertTrue(overlay.isEmpty());
        assertEquals(TestGraphs.River_A_to_Patient, new Dijkstra().find(g,overlay,TestGraphs.Ambulance_A_river, TestGraphs.River_patient, SearchObserver.NONE).totalSeconds(), 1e-9);
    }
    @Test
    void slowdownMultipliesTheTravelTime(){
        RoadGraph g=TestGraphs.smallGrid();
        Edge e=g.outgoing(0).get(0);
        ScenarioOverlay overlay=new ScenarioOverlay();
        overlay.slowDown(e.id(),0.5);
        assertEquals(20.0, overlay.cost(e), 1e-9);
        assertEquals(10.0, GraphOverlay.EMPTY.cost(e), 1e-9);
        assertEquals(10.0, e.seconds(), 1e-9);
    }
    @Test
    void factorsThatWouldSpeedTrafficUpAreRefused(){
        ScenarioOverlay overlay=new ScenarioOverlay();
        assertThrows(IllegalArgumentException.class, () -> overlay.slowDown(0, 1.5));
        assertThrows(IllegalArgumentException.class, () -> overlay.slowDown(0, 0));
    }
    @Test
    void scenarioRoundTrip(){
        ScenarioOverlay overlay = new ScenarioOverlay();
        overlay.close(3);
        overlay.close(7);
        overlay.slowDown(5, 0.4);
        Scenario saved = overlay.toScenario(9, "Rush hour");
        assertEquals("Rush hour", saved.name());
        assertEquals(9L, saved.areaId());
        ScenarioOverlay loaded = new ScenarioOverlay();
        loaded.close(1);
        loaded.load(saved);
        assertEquals(saved.closedEdgeIds(), loaded.toScenario(9, "x").closedEdgeIds());
        assertEquals(saved.speedFactors(), loaded.toScenario(9, "x").speedFactors());
    }
    private static RoadGraph district() throws IOException{
        try (InputStream input=Files.newInputStream(Path.of("data", "district.osm"))){
            return GraphBuilder.build(OsmParser.parse(input));
        }
    }
}
