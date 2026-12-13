package com.erp.coverage;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import com.erp.core.Edge;
import com.erp.core.GraphOverlay;
import com.erp.core.RoadGraph;
import com.erp.overlay.ScenarioOverlay;
import com.erp.testsupport.TestGraphs;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ReachableAreaTest{
    @Test
    void coversExactlyTheStreetsReachableInTheTimeLimit(){
        RoadGraph g = TestGraphs.smallGrid();
        ReachableArea area = new ReachableArea(g,GraphOverlay.EMPTY,new int[] {0},20);
        assertEquals(0.0, area.seconds(0), 1e-9);
        assertEquals(20.0, area.seconds(2), 1e-9);
        assertEquals(Double.POSITIVE_INFINITY, area.seconds(8));
        assertTrue(area.isCovered(edge(g, 0, 1)));
        assertTrue(area.isCovered(edge(g, 1, 2)));
        assertFalse(area.isCovered(edge(g, 2, 5)));
        assertTrue(area.isCovered(edge(g, 1, 0)));
    }
    @Test
    void eachStreetBelongsToItsClosestStation(){
        RoadGraph g=TestGraphs.smallGrid();
        ReachableArea area=new ReachableArea(g, GraphOverlay.EMPTY, new int[] {0, 8}, 30);
        assertEquals(0, area.stationOf(edge(g, 0, 1)));
        assertEquals(8, area.stationOf(edge(g, 8, 7)));
    }
    @Test
    void wholeGridIsCoveredInEightMinutes(){
        RoadGraph g=TestGraphs.smallGrid();
        ReachableArea area=new ReachableArea(g, GraphOverlay.EMPTY, new int[] {0},ReachableArea.EIGHT_MINUTES);
        assertEquals(ReachableArea.totalMeters(g), area.coveredMeters(),1e-6);
        assertEquals(2201.27, ReachableArea.totalMeters(g), 0.01);
    }
    @Test
    void closuresAndSlowdownsShrinkTheCoverage(){
        RoadGraph g=TestGraphs.riverWithBridge();
        int[] station={TestGraphs.Ambulance_A_river};
        double open=new ReachableArea(g, GraphOverlay.EMPTY,station,400).coveredMeters();
        ScenarioOverlay closed=new ScenarioOverlay();
        closed.closeStreet(g,edge(g,TestGraphs.River_bridge_1,TestGraphs.River_bridge_2));
        double withClosure=new ReachableArea(g, closed, station, 400).coveredMeters();
        assertTrue(withClosure<open);
        assertEquals(2*edge(g,TestGraphs.Ambulance_A_river,TestGraphs.River_bridge_1).meters(), withClosure, 1e-6);
    }
    static Edge edge(RoadGraph g,int from,int to){
        return g.outgoing(from).stream().filter(e->e.to()==to).findFirst().orElseThrow();
    }
    @ParameterizedTest(name = "limit {0} s: street covered = {1}")
    @CsvSource({"9.999, false", "10, true", "10.001, true"})
    void aStreetIsCoveredWhenItsEndIsReachedNoLaterThanTheLimit(double limitSeconds, boolean covered){
        RoadGraph g=TestGraphs.smallGrid();
        ReachableArea area=new ReachableArea(g, GraphOverlay.EMPTY, new int[] {0}, limitSeconds);
        assertEquals(covered, area.isCovered(edge(g, 0, 1)));
    }
}
