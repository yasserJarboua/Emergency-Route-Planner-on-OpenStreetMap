package com.erp.ui.dispatch;

import com.erp.core.Ambulance;
import com.erp.core.Hospital;
import com.erp.core.Incident;
import com.erp.core.Route;
import com.erp.dispatch.DirectionsBuilder;
import com.erp.dispatch.DispatchDecision;
import com.erp.testsupport.TestGraphs;
import com.erp.ui.map.MercatorViewport;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DispatchPanelTest {
    private static final Instant START = Instant.parse("2026-01-01T08:00:00Z");
    private final Incident incident = new Incident(1, 1, 0, 33.59, -7.63, "", "Maarif", START);
    private final Ambulance ambulance = new Ambulance(2, 200, 2, true);

    @Test
    void formatsTimesInMinutes() {
        assertEquals("1.0 min", DispatchPanel.minutes(60));
        assertEquals("4.5 min", DispatchPanel.minutes(270));
        assertEquals("0.0 min", DispatchPanel.minutes(0));
        assertEquals("unreachable", DispatchPanel.minutes(Double.POSITIVE_INFINITY));
    }

    @Test
    void summarisesTheDecision() {
        Hospital hospital = new Hospital(20, "CHU Ibn Rochd", 33.58, -7.62, 2);
        DispatchDecision decision = new DispatchDecision(incident, ambulance, new Route(List.of(), 60, 1),
                hospital, new Route(List.of(), 90, 1), START, START.plusSeconds(750));

        assertEquals(List.of(
                "Ambulance #2 (station 200)",
                "ETA to patient: 1.0 min",
                "Hospital: CHU Ibn Rochd (1.5 min)",
                "Total driving: 2.5 min",
                "Ambulance free again at 08:12:30"), DispatchPanel.summaryLines(decision));
    }

    @Test
    void saysWhenNoHospitalCanBeReached() {
        DispatchDecision decision = new DispatchDecision(incident, ambulance, new Route(List.of(), 60, 1),
                null, null, START, START.plusSeconds(720));

        assertEquals("Hospital: none reachable", DispatchPanel.summaryLines(decision).get(2));
    }

    @Test
    void listsBothLegsOfTheDirections() {
        var toPatient = List.of(new DirectionsBuilder.Instruction("Head east on Rue A for 90 m", "Rue A", 92),
                new DirectionsBuilder.Instruction("Arrive at destination", "", 0));
        var toHospital = List.of(new DirectionsBuilder.Instruction("Head north on Rue B for 110 m", "Rue B", 111),
                new DirectionsBuilder.Instruction("Arrive at destination", "", 0));

        assertEquals(List.of("TO THE PATIENT", "1. Head east on Rue A for 90 m", "2. Arrive at destination",
                        "TO THE HOSPITAL", "1. Head north on Rue B for 110 m", "2. Arrive at destination"),
                DirectionsList.lines(toPatient, toHospital));
        assertEquals(3, DirectionsList.lines(toPatient, List.of()).size());
    }

    @Test
    void mapClickReturnsTheSameRoadNodeAfterProjection() {
        var grid = TestGraphs.smallGrid();
        MercatorViewport vp = new MercatorViewport();
        vp.setSize(800, 600);
        vp.fit(grid.lat(0), grid.lon(0), grid.lat(8), grid.lon(8));

        double x = vp.toX(grid.lat(4), grid.lon(4));
        double y = vp.toY(grid.lat(4), grid.lon(4));

        assertEquals(400, x, 1e-6);
        assertEquals(300, y, 1e-6);
        assertEquals(grid.lat(4), vp.toLat(x, y), 1e-9);
        assertEquals(grid.lon(4), vp.toLon(x, y), 1e-9);
        assertEquals(grid.nearestNode(grid.lat(8), grid.lon(8)),
                grid.nearestNode(vp.toLat(vp.toX(grid.lat(8), grid.lon(8)), vp.toY(grid.lat(8), grid.lon(8))),
                        vp.toLon(vp.toX(grid.lat(8), grid.lon(8)), vp.toY(grid.lat(8), grid.lon(8)))));
    }
}
