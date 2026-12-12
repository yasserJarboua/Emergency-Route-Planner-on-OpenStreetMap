package com.erp.db;

import com.erp.core.Area;
import com.erp.core.Incident;
import com.erp.testsupport.TestGraphs;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReportQueriesTest {
    private Database database;
    private JdbcIncidentDao incidents;
    private ReportQueries reports;

    @BeforeEach
    void openDatabase() {
        database = Database.inMemory();
        JdbcAreaDao areas = new JdbcAreaDao(database);
        areas.save(new Area(0, "Centre", 33.5, -7.7, 33.6, -7.6, Instant.EPOCH), TestGraphs.smallGrid());
        areas.save(new Area(0, "Anfa", 33.5, -7.7, 33.6, -7.6, Instant.EPOCH), TestGraphs.smallGrid());
        incidents = new JdbcIncidentDao(database);
        reports = new ReportQueries(database);

        dispatch(1, "Maarif", "2026-01-01T08:05:00Z", 100);
        dispatch(1, "Maarif", "2026-01-01T08:55:00Z", 200);
        dispatch(1, "Gauthier", "2026-01-01T17:10:00Z", 600);
        dispatch(2, "Anfa", "2026-01-01T08:30:00Z", 999);
        incidents.save(new Incident(0, 1, 0, 0, 0, "", "Maarif", Instant.parse("2026-01-01T09:00:00Z")));
    }

    @AfterEach
    void closeDatabase() {
        database.close();
    }

    @Test
    void averageResponseTimePerDistrictSlowestFirst() {
        assertEquals(List.of(
                new ReportQueries.DistrictAverage("Gauthier", 1, 600.0),
                new ReportQueries.DistrictAverage("Maarif", 2, 150.0)), reports.averageResponseByDistrict(1));
    }

    @Test
    void averageResponseTimePerHourOfTheDay() {
        assertEquals(List.of(
                new ReportQueries.HourAverage(8, 2, 150.0),
                new ReportQueries.HourAverage(17, 1, 600.0)), reports.averageResponseByHour(1));
    }

    @Test
    void anAreaWithoutDispatchesHasEmptyReports() {
        assertTrue(reports.averageResponseByDistrict(99).isEmpty());
        assertTrue(reports.averageResponseByHour(99).isEmpty());
    }

    private void dispatch(long area, String district, String at, double seconds) {
        long id = incidents.save(new Incident(0, area, 0, 33.58, -7.62, "", district, Instant.parse(at)));
        incidents.recordDispatch(id, 1, 0, 0, seconds, 0.0, null);
    }
}
