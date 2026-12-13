package com.erp.dispatch;

import com.erp.core.Ambulance;
import com.erp.core.Edge;
import com.erp.core.GraphOverlay;
import com.erp.core.Hospital;
import com.erp.core.Incident;
import com.erp.core.RoadGraph;
import com.erp.overlay.ScenarioOverlay;
import com.erp.testsupport.TestGraphs;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DispatchEngineTest {
    private static final Instant START = Instant.parse("2026-01-01T08:00:00Z");
    private static final Duration ON_SCENE = Duration.ofMinutes(10);

    private final SimulatedClock clock = new SimulatedClock(START);

    // One-way trap: A (node 1) is ~100 m from the patient but the street is one-way the wrong way (300 s);
    // B (node 2) is ~500 m away on a two-way street (60 s).
    private final RoadGraph oneWay = TestGraphs.oneWayTrap();
    private final Ambulance ambulanceA = new Ambulance(1, 100, TestGraphs.Ambulance_A, true);
    private final Ambulance ambulanceB = new Ambulance(2, 200, TestGraphs.Ambulance_B, true);
    // Node 3 is closer to the patient in a straight line (130 s by road); node 2 is 60 s by road.
    private final Hospital straightLineClosest = hospitalAt(oneWay, 10, "Straight-line closest", 3);
    private final Hospital fastest = hospitalAt(oneWay, 20, "Fastest by road", 2);

    @Test
    void choosesTheAmbulanceWithTheShortestTravelTimeAcrossAOneWayStreet() {
        DispatchEngine engine = engine(oneWay, GraphOverlay.EMPTY, List.of(ambulanceA, ambulanceB));

        DispatchDecision decision = engine.dispatch(incidentAt(oneWay, TestGraphs.Patient)).orElseThrow();

        assertEquals(ambulanceB, decision.ambulance());
        assertEquals(TestGraphs.B_to_patient_sec, decision.responseSeconds());
        assertEquals(TestGraphs.Ambulance_B, decision.toPatient().edges().get(0).from());
        assertEquals(TestGraphs.Patient, decision.toPatient().edges().get(0).to());
    }

    @Test
    void choosesTheAmbulanceOnThePatientsSideOfTheRiver() {
        RoadGraph river = TestGraphs.riverWithBridge();
        Ambulance acrossTheRiver = new Ambulance(1, 100, TestGraphs.Ambulance_A_river, true);
        Ambulance sameBank = new Ambulance(2, 200, TestGraphs.Ambulance_B_river, true);
        Hospital hospital = hospitalAt(river, 10, "Riverside", TestGraphs.Ambulance_B_river);
        AmbulanceFleet fleet = new AmbulanceFleet(clock, List.of(acrossTheRiver, sameBank));
        DispatchEngine engine = new DispatchEngine(river, GraphOverlay.EMPTY, fleet, List.of(hospital), ON_SCENE);

        DispatchDecision decision = engine.dispatch(incidentAt(river, TestGraphs.River_patient)).orElseThrow();

        assertEquals(sameBank, decision.ambulance());
        assertEquals(TestGraphs.River_B_to_Patient, decision.responseSeconds());
    }

    @Test
    void takesThePatientToTheHospitalWithTheShortestTravelTime() {
        DispatchEngine engine = engine(oneWay, GraphOverlay.EMPTY, List.of(ambulanceA, ambulanceB));

        DispatchDecision decision = engine.dispatch(incidentAt(oneWay, TestGraphs.Patient)).orElseThrow();

        assertTrue(decision.hasHospital());
        assertEquals(fastest, decision.hospital());
        assertEquals(60.0, decision.toHospital().totalSeconds());
        assertEquals(TestGraphs.Patient, decision.toHospital().edges().get(0).from());
        assertEquals(120.0, decision.drivingSeconds());
    }

    @Test
    void aClosedStreetIsNeverUsed() {
        ScenarioOverlay overlay = new ScenarioOverlay();
        Edge twoWayStreet = oneWay.outgoing(TestGraphs.Ambulance_B).get(0);
        overlay.closeStreet(oneWay, twoWayStreet);
        DispatchEngine engine = engine(oneWay, overlay, List.of(ambulanceA, ambulanceB));

        DispatchDecision decision = engine.dispatch(incidentAt(oneWay, TestGraphs.Patient)).orElseThrow();

        assertEquals(ambulanceA, decision.ambulance());
        assertEquals(TestGraphs.A_to_patient_sec, decision.responseSeconds());
        assertEquals(straightLineClosest, decision.hospital());
        assertEquals(130.0, decision.toHospital().totalSeconds());
        assertTrue(Stream.concat(decision.toPatient().edges().stream(), decision.toHospital().edges().stream())
                .noneMatch(overlay::isClosed));
    }

    @Test
    void theDispatchedAmbulanceIsBusySoTheNextIncidentGetsAnotherOne() {
        DispatchEngine engine = engine(oneWay, GraphOverlay.EMPTY, List.of(ambulanceA, ambulanceB));

        DispatchDecision first = engine.dispatch(incidentAt(oneWay, TestGraphs.Patient)).orElseThrow();
        DispatchDecision second = engine.dispatch(incidentAt(oneWay, TestGraphs.Patient)).orElseThrow();

        assertEquals(ambulanceB, first.ambulance());
        assertEquals(ambulanceA, second.ambulance());
        assertEquals(TestGraphs.A_to_patient_sec, second.responseSeconds());
    }

    @Test
    void theAmbulanceIsFreeAgainAfterPatientSceneHospitalAndReturnToBase() {
        AmbulanceFleet fleet = new AmbulanceFleet(clock, List.of(ambulanceB));
        DispatchEngine engine = new DispatchEngine(oneWay, GraphOverlay.EMPTY, fleet, List.of(fastest), ON_SCENE);

        DispatchDecision decision = engine.dispatch(incidentAt(oneWay, TestGraphs.Patient)).orElseThrow();

        // 60 s to the patient + 600 s on scene + 60 s to the hospital + 0 s back (hospital is at the base node).
        assertEquals(START, decision.dispatchedAt());
        assertEquals(START.plusSeconds(720), decision.freeAt());
        assertTrue(engine.dispatch(incidentAt(oneWay, TestGraphs.Patient)).isEmpty());

        clock.advance(Duration.ofSeconds(719));
        assertFalse(fleet.isAvailable(ambulanceB.id()));

        clock.advance(Duration.ofSeconds(1));
        assertTrue(fleet.isAvailable(ambulanceB.id()));
        assertEquals(ambulanceB, engine.dispatch(incidentAt(oneWay, TestGraphs.Patient)).orElseThrow().ambulance());
    }

    @Test
    void outOfServiceAmbulancesAreNeverSent() {
        Ambulance outOfService = new Ambulance(2, 200, TestGraphs.Ambulance_B, false);
        DispatchEngine engine = engine(oneWay, GraphOverlay.EMPTY, List.of(ambulanceA, outOfService));

        DispatchDecision decision = engine.dispatch(incidentAt(oneWay, TestGraphs.Patient)).orElseThrow();

        assertEquals(ambulanceA, decision.ambulance());
    }

    @Test
    void noDecisionWhenNoAmbulanceIsAvailable() {
        DispatchEngine engine = engine(oneWay, GraphOverlay.EMPTY,
                List.of(new Ambulance(1, 100, TestGraphs.Ambulance_A, false)));

        assertTrue(engine.dispatch(incidentAt(oneWay, TestGraphs.Patient)).isEmpty());
    }

    @Test
    void noDecisionWhenNoAmbulanceCanReachThePatient() {
        ScenarioOverlay overlay = new ScenarioOverlay();
        overlay.close(oneWay.outgoing(TestGraphs.Ambulance_A).get(0).id());
        overlay.close(oneWay.outgoing(TestGraphs.Ambulance_B).get(0).id());
        AmbulanceFleet fleet = new AmbulanceFleet(clock, List.of(ambulanceA, ambulanceB));
        DispatchEngine engine = new DispatchEngine(oneWay, overlay, fleet, List.of(fastest), ON_SCENE);

        assertTrue(engine.dispatch(incidentAt(oneWay, TestGraphs.Patient)).isEmpty());
        assertTrue(fleet.isAvailable(ambulanceA.id()));
        assertTrue(fleet.isAvailable(ambulanceB.id()));
    }

    @Test
    void stillSendsAnAmbulanceWhenNoHospitalCanBeReached() {
        AmbulanceFleet fleet = new AmbulanceFleet(clock, List.of(ambulanceB));
        DispatchEngine engine = new DispatchEngine(oneWay, GraphOverlay.EMPTY, fleet, List.of(), ON_SCENE);

        DispatchDecision decision = engine.dispatch(incidentAt(oneWay, TestGraphs.Patient)).orElseThrow();

        assertFalse(decision.hasHospital());
        assertNull(decision.toHospital());
        // 60 s to the patient + 600 s on scene + 60 s from the patient back to the base.
        assertEquals(START.plusSeconds(720), decision.freeAt());
    }

    @Test
    void anAmbulanceThatCannotDriveBackIsBusyUntilItReachesTheHospital() {
        ScenarioOverlay overlay = new ScenarioOverlay();
        overlay.close(oneWay.outgoing(3).stream().filter(e -> e.to() == TestGraphs.Patient).findFirst().orElseThrow().id());
        Hospital acrossTheOneWay = hospitalAt(oneWay, 30, "Across the one-way street", TestGraphs.Ambulance_A);
        AmbulanceFleet fleet = new AmbulanceFleet(clock, List.of(ambulanceB));
        DispatchEngine engine = new DispatchEngine(oneWay, overlay, fleet, List.of(acrossTheOneWay), ON_SCENE);

        DispatchDecision decision = engine.dispatch(incidentAt(oneWay, TestGraphs.Patient)).orElseThrow();

        assertEquals(acrossTheOneWay, decision.hospital());
        assertEquals(10.0, decision.toHospital().totalSeconds());
        assertEquals(START.plusSeconds(60 + 600 + 10), decision.freeAt());
    }

    @Test
    void timeOnSceneCanBeZeroButNotNegative() {
        AmbulanceFleet fleet = new AmbulanceFleet(clock, List.of(ambulanceB));

        assertDoesNotThrow(() -> new DispatchEngine(oneWay, GraphOverlay.EMPTY, fleet, List.of(), Duration.ZERO));
        assertThrows(IllegalArgumentException.class,
                () -> new DispatchEngine(oneWay, GraphOverlay.EMPTY, fleet, List.of(), Duration.ofSeconds(-1)));
    }

    private DispatchEngine engine(RoadGraph graph, GraphOverlay overlay, List<Ambulance> ambulances) {
        AmbulanceFleet fleet = new AmbulanceFleet(clock, ambulances);
        return new DispatchEngine(graph, overlay, fleet, List.of(straightLineClosest, fastest), ON_SCENE);
    }

    private static Hospital hospitalAt(RoadGraph graph, long id, String name, int node) {
        return new Hospital(id, name, graph.lat(node), graph.lon(node), node);
    }

    private Incident incidentAt(RoadGraph graph, int node) {
        return new Incident(1, 1, node, graph.lat(node), graph.lon(node), "", "Test district", clock.now());
    }
}
