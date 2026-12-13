package com.erp.ui;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import com.erp.algo.Dijkstra;
import com.erp.core.Edge;
import com.erp.core.RoadGraph;
import com.erp.core.Route;
import com.erp.core.SearchObserver;
import com.erp.overlay.ScenarioOverlay;
import com.erp.overlay.SlowDown;
import com.erp.overlay.ToggleStreet;
import com.erp.testsupport.TestGraphs;
import com.erp.ui.live.ClosureTool;
import com.erp.ui.live.RushHourTool;
import org.junit.jupiter.api.Test;

class ClosureToolTest{
    @Test
    void clickFindsTheStreetUnderTheMouse(){
        RoadGraph g=TestGraphs.smallGrid();
        double lat=(g.lat(4) + g.lat(5))/2+0.00003;
        double lon=(g.lon(4) + g.lon(5))/2;
        Edge e=ClosureTool.nearestEdge(g,lat,lon);
        assertTrue((e.from()==4&&e.to()==5)||(e.from()==5&&e.to()==4),"got "+e);
    }
    @Test
    void clickClosesBothDirectionsAndASecondClickReopens(){
        RoadGraph g=TestGraphs.smallGrid();
        ScenarioOverlay overlay=new ScenarioOverlay();
        double lat=(g.lat(0)+g.lat(1))/2;
        double lon=(g.lon(0)+g.lon(1))/2;
        Edge closed = ClosureTool.nearestEdge(g, lat, lon);
        new ToggleStreet(overlay, g, closed).apply();
        assertTrue(overlay.isClosed(closed));
        assertTrue(overlay.isClosed(ScenarioOverlay.reverseOf(g,closed)));
        assertEquals(2, overlay.toScenario(1, "x").closedEdgeIds().size());
        new ToggleStreet(overlay, g, ClosureTool.nearestEdge(g, lat, lon)).apply();
        assertTrue(overlay.isEmpty());
    }
    @Test
    void closingAStreetOnTheRouteGivesANewRouteThatAvoidsIt(){
        RoadGraph g=TestGraphs.smallGrid();
        ScenarioOverlay overlay=new ScenarioOverlay();
        Dijkstra dijkstra=new Dijkstra();
        Route before=dijkstra.find(g, overlay, 0, 2, SearchObserver.NONE);
        Edge onRoute=before.edges().get(1);
        double lat=(g.lat(onRoute.from()) + g.lat(onRoute.to()))/2;
        double lon=(g.lon(onRoute.from()) + g.lon(onRoute.to()))/2;
        new ToggleStreet(overlay, g, ClosureTool.nearestEdge(g, lat, lon)).apply();
        Route after=dijkstra.find(g, overlay,0, 2, SearchObserver.NONE);
        assertFalse(after.edges().contains(onRoute));
        assertEquals(20.0, before.totalSeconds(),1e-9);
        assertEquals(40.0, after.totalSeconds(),1e-9);
    }
    @Test
    void rushHourSlowsOnlyTheStreetsInsideTheCircle() {
        RoadGraph g=TestGraphs.smallGrid();
        ScenarioOverlay overlay=new ScenarioOverlay();
        assertEquals(0,RushHourTool.edgesAround(g, g.lat(0), g.lon(0), 60).size());
        new SlowDown(overlay, RushHourTool.edgesAround(g, g.lat(0), g.lon(0), 110), 0.5).apply();
        assertEquals(4,overlay.toScenario(1, "x").speedFactors().size());
        Edge inside=g.outgoing(0).get(0);
        Edge outside=g.outgoing(8).get(0);
        assertEquals(20.0, overlay.cost(inside),1e-9);
        assertEquals(10.0, overlay.cost(outside),1e-9);
        assertEquals(20.0, new Dijkstra().find(g, overlay,0,1,SearchObserver.NONE).totalSeconds(),1e-9);
    }
}
