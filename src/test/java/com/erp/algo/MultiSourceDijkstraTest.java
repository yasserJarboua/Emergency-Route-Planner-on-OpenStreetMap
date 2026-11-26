package com.erp.algo;

import com.erp.core.Edge;
import com.erp.core.GraphOverlay;
import com.erp.core.RoadGraph;
import com.erp.overlay.ScenarioOverlay;
import com.erp.testsupport.TestGraphs;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MultiSourceDijkstraTest {
    private final MultiSourceDijkstra search = new MultiSourceDijkstra();

    @Test
    void choosesTheFasterAmbulanceOnOneWayRoads() {
        RoadGraph graph = TestGraphs.oneWayTrap();
        var result = search.find(graph, GraphOverlay.EMPTY,
                List.of(TestGraphs.Ambulance_A, TestGraphs.Ambulance_B), TestGraphs.Patient).orElseThrow();

        assertEquals(TestGraphs.Ambulance_B, result.sourceNode());
        assertEquals(TestGraphs.B_to_patient_sec, result.route().totalSeconds());
        assertEquals(graph.outgoing(TestGraphs.Ambulance_B), result.route().edges());
    }

    @Test
    void choosesTheAmbulanceOnThePatientsSideOfTheRiver() {
        var result = search.find(TestGraphs.riverWithBridge(), GraphOverlay.EMPTY,
                List.of(TestGraphs.Ambulance_A_river, TestGraphs.Ambulance_B_river),
                TestGraphs.River_patient).orElseThrow();

        assertEquals(TestGraphs.Ambulance_B_river, result.sourceNode());
        assertEquals(TestGraphs.River_B_to_Patient, result.route().totalSeconds());
        assertEquals(TestGraphs.River_patient, result.route().edges().get(0).to());
    }

    @Test
    void choosesTheDetourWhenTheFasterAmbulancesRoadIsClosed() {
        RoadGraph graph = TestGraphs.oneWayTrap();
        ScenarioOverlay overlay = new ScenarioOverlay();
        overlay.close(graph.outgoing(TestGraphs.Ambulance_B).get(0).id());

        var result = search.find(graph, overlay,
                List.of(TestGraphs.Ambulance_A, TestGraphs.Ambulance_B), TestGraphs.Patient).orElseThrow();

        assertEquals(TestGraphs.Ambulance_A, result.sourceNode());
        assertEquals(TestGraphs.A_to_patient_sec, result.route().totalSeconds());
        assertEquals(TestGraphs.Ambulance_A, result.route().edges().get(0).from());
        assertEquals(List.of(3, TestGraphs.Patient), result.route().edges().stream().map(Edge::to).toList());
    }

    @Test
    void trafficCanChangeWhichAmbulanceArrivesFirst() {
        RoadGraph graph = TestGraphs.oneWayTrap();
        ScenarioOverlay overlay = new ScenarioOverlay();
        overlay.slowDown(graph.outgoing(TestGraphs.Ambulance_B).get(0).id(), 0.1);

        var result = search.find(graph, overlay,
                List.of(TestGraphs.Ambulance_A, TestGraphs.Ambulance_B), TestGraphs.Patient).orElseThrow();

        assertEquals(TestGraphs.Ambulance_A, result.sourceNode());
        assertEquals(TestGraphs.A_to_patient_sec, result.route().totalSeconds());
    }

    @Test
    void returnsNoResultWithoutCandidates() {
        assertTrue(search.find(TestGraphs.smallGrid(), GraphOverlay.EMPTY, List.of(), 8).isEmpty());
    }

    @Test
    void returnsNoResultWhenNoCandidateCanReachThePatient() {
        RoadGraph graph = TestGraphs.oneWayTrap();
        ScenarioOverlay overlay = new ScenarioOverlay();
        overlay.close(graph.outgoing(TestGraphs.Ambulance_A).get(0).id());
        overlay.close(graph.outgoing(TestGraphs.Ambulance_B).get(0).id());

        assertTrue(search.find(graph, overlay,
                List.of(TestGraphs.Ambulance_A, TestGraphs.Ambulance_B), TestGraphs.Patient).isEmpty());
    }

    @Test
    void aCandidateAlreadyAtThePatientNeedsNoTravel() {
        var result = search.find(TestGraphs.smallGrid(), GraphOverlay.EMPTY, List.of(4, 4), 4).orElseThrow();

        assertEquals(4, result.sourceNode());
        assertEquals(0.0, result.route().totalSeconds());
        assertTrue(result.route().edges().isEmpty());
        assertEquals(1, result.route().visitedNodes());
    }
}
