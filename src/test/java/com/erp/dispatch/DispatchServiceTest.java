package com.erp.dispatch;

import com.erp.core.Ambulance;
import com.erp.core.GraphOverlay;
import com.erp.core.Hospital;
import com.erp.core.Incident;
import com.erp.core.RoadGraph;
import com.erp.testsupport.InMemoryDaos;
import com.erp.testsupport.TestGraphs;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DispatchServiceTest {
    private static final Instant START = Instant.parse("2026-01-01T08:00:00Z");
    private static final long AREA = 7;

    private final RoadGraph graph = TestGraphs.oneWayTrap();
    private final SimulatedClock clock = new SimulatedClock(START);
    private final InMemoryDaos.Incidents incidents = new InMemoryDaos.Incidents();
    private final AtomicLong ids = new AtomicLong(100);

    @Test
    void logsTheIncidentAndTheDecisionWithItsResponseTime() {
        Hospital hospital = new Hospital(20, "Fastest", graph.lat(2), graph.lon(2), 2);
        DispatchService service = service(List.of(new Ambulance(2, 200, TestGraphs.Ambulance_B, true)),
                List.of(hospital));

        DispatchDecision decision = service.report(TestGraphs.Patient, 33.59, -7.63,
                "Boulevard Zerktouni", "Maarif").orElseThrow();

        Incident logged = incidents.findByArea(AREA).get(0);
        assertEquals(new Incident(101, AREA, TestGraphs.Patient, 33.59, -7.63,
                "Boulevard Zerktouni", "Maarif", START), logged);
        assertEquals(logged, decision.incident());
        assertEquals(List.of(new InMemoryDaos.Incidents.Dispatch(101, 2, 20, TestGraphs.B_to_patient_sec)),
                incidents.dispatches());
    }

    @Test
    void logsTheIncidentButNoDispatchWhenNoAmbulanceIsFree() {
        DispatchService service = service(List.of(new Ambulance(1, 100, TestGraphs.Ambulance_A, false)), List.of());

        assertTrue(service.report(TestGraphs.Patient, 33.59, -7.63, "Maarif").isEmpty());

        assertEquals(1, incidents.findByArea(AREA).size());
        assertTrue(incidents.dispatches().isEmpty());
    }

    @Test
    void storesNoHospitalWhenNoneCanBeReached() {
        DispatchService service = service(List.of(new Ambulance(2, 200, TestGraphs.Ambulance_B, true)), List.of());

        service.report(TestGraphs.Patient, 33.59, -7.63, "Maarif").orElseThrow();

        assertEquals(DispatchService.NO_HOSPITAL, incidents.dispatches().get(0).hospitalId());
    }

    @Test
    void ambulanceStaysAvailableIfRecordingTheDecisionFails() {
        Ambulance ambulance = new Ambulance(2, 200, TestGraphs.Ambulance_B, true);
        AmbulanceFleet fleet = new AmbulanceFleet(clock, List.of(ambulance));
        DispatchEngine engine = new DispatchEngine(graph, GraphOverlay.EMPTY, fleet, List.of(), Duration.ZERO);
        Incident incident = new Incident(101, AREA, TestGraphs.Patient, 33.59, -7.63, "Maarif", START);

        assertThrows(IllegalStateException.class, () -> engine.dispatch(incident, decision -> {
            throw new IllegalStateException("Could not save decision");
        }));
        assertTrue(fleet.isAvailable(ambulance.id()));
    }

    private DispatchService service(List<Ambulance> ambulances, List<Hospital> hospitals) {
        AmbulanceFleet fleet = new AmbulanceFleet(clock, ambulances);
        DispatchEngine engine = new DispatchEngine(graph, GraphOverlay.EMPTY, fleet, hospitals, Duration.ofMinutes(10));
        return new DispatchService(engine, incidents, clock, AREA, ids::incrementAndGet);
    }
}
