package com.erp.dispatch;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.erp.core.Ambulance;
import com.erp.core.GraphOverlay;
import com.erp.core.Hospital;
import com.erp.core.Incident;
import com.erp.core.IncidentDao;
import com.erp.core.RoadGraph;
import com.erp.testsupport.TestGraphs;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DispatchServiceInteractionTest {
    private static final Instant START = Instant.parse("2026-01-01T08:00:00Z");
    private static final long AREA = 7;
    private static final long INCIDENT_ID = 42;

    @Mock
    private IncidentDao incidents;

    @Captor
    private ArgumentCaptor<Incident> savedIncident;

    private final RoadGraph graph = TestGraphs.oneWayTrap();
    private final SimulatedClock clock = new SimulatedClock(START);
    private final Ambulance ambulance = new Ambulance(2, 200, TestGraphs.Ambulance_B, true);
    private final Hospital hospital = new Hospital(20, "Fastest", graph.lat(2), graph.lon(2), 2);

    @Test
    void theIncidentIsSavedWithItsAddressDistrictAndTheSimulatedTime() {
        when(incidents.save(any())).thenReturn(INCIDENT_ID);

        service(fleet(ambulance)).report(TestGraphs.Patient, 33.59, -7.63, "12 Rue Ibnou Majid", "Maarif");

        verify(incidents).save(savedIncident.capture());
        Incident incident = savedIncident.getValue();
        assertAll(
                () -> assertEquals(AREA, incident.areaId()),
                () -> assertEquals(TestGraphs.Patient, incident.nodeId()),
                () -> assertEquals("12 Rue Ibnou Majid", incident.address()),
                () -> assertEquals("Maarif", incident.district()),
                () -> assertEquals(START, incident.reportedAt()));
    }

    @Test
    void theDecisionIsLoggedAfterTheIncidentUnderTheIdTheDatabaseGaveIt() {
        when(incidents.save(any())).thenReturn(INCIDENT_ID);

        service(fleet(ambulance)).report(TestGraphs.Patient, 33.59, -7.63, "", "Maarif");

        InOrder order = inOrder(incidents);
        order.verify(incidents).save(any());
        order.verify(incidents).recordDispatch(INCIDENT_ID, ambulance.id(), ambulance.stationId(), hospital.id(),
                60.0, 60.0, START);
    }

    @Test
    void noDispatchIsLoggedWhenNoAmbulanceIsFree() {
        when(incidents.save(any())).thenReturn(INCIDENT_ID);

        assertTrue(service(fleet()).report(TestGraphs.Patient, 33.59, -7.63, "", "Maarif").isEmpty());

        verify(incidents).save(any());
        verify(incidents, never()).recordDispatch(anyLong(), anyLong(), anyLong(), anyLong(),
                anyDouble(), anyDouble(), any());
    }

    @Test
    void whenTheDecisionCannotBeLoggedTheErrorReachesTheCallerAndTheAmbulanceStaysFree() {
        when(incidents.save(any())).thenReturn(INCIDENT_ID);
        doThrow(new IllegalStateException("disk full")).when(incidents).recordDispatch(anyLong(), anyLong(),
                anyLong(), anyLong(), anyDouble(), anyDouble(), any());
        AmbulanceFleet fleet = fleet(ambulance);

        assertThrows(IllegalStateException.class,
                () -> service(fleet).report(TestGraphs.Patient, 33.59, -7.63, "", "Maarif"));

        assertTrue(fleet.isAvailable(ambulance.id()));
    }

    private AmbulanceFleet fleet(Ambulance... ambulances) {
        return new AmbulanceFleet(clock, List.of(ambulances));
    }

    private DispatchService service(AmbulanceFleet fleet) {
        DispatchEngine engine = new DispatchEngine(graph, GraphOverlay.EMPTY, fleet, List.of(hospital),
                Duration.ofMinutes(10));
        return new DispatchService(engine, incidents, clock, AREA);
    }
}
