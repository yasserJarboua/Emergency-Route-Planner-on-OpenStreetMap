package com.erp.algo;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import com.erp.core.GraphOverlay;
import com.erp.core.RoadGraph;
import com.erp.core.Route;
import com.erp.core.SearchObserver;
import com.erp.testsupport.TestGraphs;
import org.junit.jupiter.api.Test;

class AStarTest{
    private final AStar aStar = new AStar();
    @Test
    void sameAnswersAsTheHandDrawnGraphs(){
        assertEquals(TestGraphs.Grid_0_8,aStar.find(TestGraphs.smallGrid(), GraphOverlay.EMPTY, 0, 8, SearchObserver.NONE).totalSeconds(), 1e-9);
        assertEquals(TestGraphs.A_to_patient_sec,aStar.find(TestGraphs.oneWayTrap(), GraphOverlay.EMPTY, TestGraphs.Ambulance_A,TestGraphs.Patient, SearchObserver.NONE).totalSeconds(), 1e-9);
        assertEquals(TestGraphs.River_A_to_Patient,aStar.find(TestGraphs.riverWithBridge(), GraphOverlay.EMPTY, TestGraphs.Ambulance_A_river, TestGraphs.River_patient, SearchObserver.NONE).totalSeconds(), 1e-9);
    }
    @Test
    void everyPairOfTheGridMatchesDijkstra(){
        RoadGraph g=TestGraphs.smallGrid();
        Dijkstra dijkstra=new Dijkstra();
        for (int from=0;from<g.nodeCount();from++){
            for (int to=0;to<g.nodeCount();to++){
                Route a = aStar.find(g,GraphOverlay.EMPTY,from,to,SearchObserver.NONE);
                Route d = dijkstra.find(g,GraphOverlay.EMPTY,from, to,SearchObserver.NONE);
                assertEquals(d.totalSeconds(), a.totalSeconds(), 1e-9);
                DijkstraTest.assertRouteIsConnected(a,from,to);
            }
        }
    }
    @Test
    void goesTowardsTheGoalSoItVisitsFewerNodesOnTheGrid(){
        RoadGraph g=TestGraphs.smallGrid();
        int byAStar=aStar.find(g, GraphOverlay.EMPTY, 0, 3, SearchObserver.NONE).visitedNodes();
        int byDijkstra=new Dijkstra().find(g, GraphOverlay.EMPTY, 0, 3, SearchObserver.NONE).visitedNodes();
        assertTrue(byAStar < byDijkstra, "A* " + byAStar+" should be below Dijkstra "+byDijkstra);
    }
    @Test
    void noPathAndSameNode(){
        assertFalse(aStar.find(TestGraphs.riverWithBridge(),DijkstraTest.bridgeClosed(),TestGraphs.Ambulance_A_river, TestGraphs.River_patient,SearchObserver.NONE).found());
        Route same = aStar.find(TestGraphs.smallGrid(), GraphOverlay.EMPTY, 4, 4, SearchObserver.NONE);
        assertTrue(same.found());
        assertEquals(0.0,same.totalSeconds(),1e-9);
    }
}
