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

    @Test
    void findsTheHospitalWithTheShortestTravelTimeNotTheClosestInAStraightLine() {
        RoadGraph graph = TestGraphs.oneWayTrap();
        // Node 3 is closer to the patient in a straight line, but takes 130 s; node 2 takes 60 s.
        var result = search.findNearestTarget(graph, GraphOverlay.EMPTY, TestGraphs.Patient, List.of(3, 2))
                .orElseThrow();

        assertEquals(TestGraphs.Patient, result.sourceNode());
        assertEquals(2, result.targetNode());
        assertEquals(60.0, result.route().totalSeconds());
        assertEquals(List.of(2), result.route().edges().stream().map(Edge::to).toList());
    }

    @Test
    void nearestTargetAvoidsClosedStreets() {
        RoadGraph graph = TestGraphs.oneWayTrap();
        ScenarioOverlay overlay = new ScenarioOverlay();
        overlay.closeStreet(graph, graph.outgoing(TestGraphs.Ambulance_B).get(0));

        var result = search.findNearestTarget(graph, overlay, TestGraphs.Patient, List.of(3, 2)).orElseThrow();

        assertEquals(3, result.targetNode());
        assertEquals(130.0, result.route().totalSeconds());
    }

    @Test
    void theStartItselfIsTheNearestTargetWhenItIsOne() {
        var result = search.findNearestTarget(TestGraphs.smallGrid(), GraphOverlay.EMPTY, 4, List.of(8, 4))
                .orElseThrow();

        assertEquals(4, result.targetNode());
        assertEquals(0.0, result.route().totalSeconds());
    }

    @Test
    void returnsNoTargetWhenNoneIsGivenOrReachable() {
        RoadGraph graph = TestGraphs.oneWayTrap();
        ScenarioOverlay overlay = new ScenarioOverlay();
        for (var edge : graph.outgoing(TestGraphs.Patient)) {
            overlay.close(edge.id());
        }

        assertTrue(search.findNearestTarget(graph, GraphOverlay.EMPTY, 0, List.of()).isEmpty());
        assertTrue(search.findNearestTarget(graph, overlay, TestGraphs.Patient, List.of(2, 3)).isEmpty());
    }
}
