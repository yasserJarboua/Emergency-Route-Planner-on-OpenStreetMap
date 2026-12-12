package com.erp.db;

import com.erp.core.Area;
import com.erp.core.Incident;
import com.erp.testsupport.TestGraphs;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JdbcIncidentDaoTest {
    private Database database;
    private JdbcIncidentDao dao;

    private final Incident early = new Incident(0, 1, 1, 33.58, -7.62, "Boulevard Zerktouni", "Maarif",
            Instant.parse("2026-01-01T08:15:30.250Z"));
    private final Incident late = new Incident(0, 1, 2, 33.59, -7.63, "", "Gauthier",
            Instant.parse("2026-01-01T17:40:00Z"));
    private final Incident otherArea = new Incident(0, 2, 3, 33.60, -7.64, "", "Anfa",
            Instant.parse("2026-01-01T09:00:00Z"));

    @BeforeEach
    void openDatabase() {
        database = Database.inMemory();
        JdbcAreaDao areas = new JdbcAreaDao(database);
        areas.save(new Area(0, "Centre", 33.5, -7.7, 33.6, -7.6, Instant.EPOCH), TestGraphs.smallGrid());
        areas.save(new Area(0, "Anfa", 33.5, -7.7, 33.6, -7.6, Instant.EPOCH), TestGraphs.smallGrid());
        dao = new JdbcIncidentDao(database);
    }

    @AfterEach
    void closeDatabase() {
        database.close();
    }

    @Test
    void savesIncidentsAndFindsThemByAreaInTimeOrder() {
        long lateId = dao.save(late);
        long otherAreaId = dao.save(otherArea);
        long earlyId = dao.save(early);

        assertEquals(List.of(withId(early, earlyId), withId(late, lateId)), dao.findByArea(1));
        assertEquals(List.of(withId(otherArea, otherAreaId)), dao.findByArea(2));
        assertTrue(dao.findByArea(99).isEmpty());
    }

    @Test
    void recordsADispatchDecisionWithItsResponseTime() throws SQLException {
        long id = dao.save(early);

        Instant decidedAt = early.reportedAt().plusSeconds(10);
        dao.recordDispatch(id, 5, 21, -150779200, 312.5, 95.0, decidedAt);

        try (Statement st = database.connection().createStatement();
             ResultSet rs = st.executeQuery("SELECT * FROM dispatch_decisions")) {
            assertTrue(rs.next());
            assertEquals(id, rs.getLong("incident_id"));
            assertEquals(5, rs.getLong("ambulance_id"));
            assertEquals(21, rs.getLong("station_id"));
            assertEquals(-150779200, rs.getLong("hospital_id"));
            assertEquals(312.5, rs.getDouble("seconds_to_patient"));
            assertEquals(95.0, rs.getDouble("seconds_to_hospital"));
            assertEquals(decidedAt, Instant.parse(rs.getString("decided_at")));
        }
    }

    @Test
    void storesZeroWhenNoHospitalIsReachable() throws SQLException {
        long id = dao.save(early);

        dao.recordDispatch(id, 5, 0, 0, 60.0, 0.0, null);

        try (Statement st = database.connection().createStatement();
             ResultSet rs = st.executeQuery("SELECT hospital_id, seconds_to_hospital, decided_at FROM dispatch_decisions")) {
            assertTrue(rs.next());
            assertEquals(0, rs.getLong("hospital_id"));
            assertEquals(0.0, rs.getDouble("seconds_to_hospital"));
            assertEquals(early.reportedAt(), Instant.parse(rs.getString("decided_at")));
        }
    }

    @Test
    void rejectsADispatchForAnUnknownIncident() {
        assertThrows(DataAccessException.class, () -> dao.recordDispatch(404, 5, 0, 1, 60.0, 0.0, null));
    }

    @Test
    void theDatabaseGivesEachIncidentANewIdEvenAfterARestart() {
        long first = dao.save(early);
        long afterRestart = new JdbcIncidentDao(database).save(early);

        assertNotEquals(first, afterRestart);
        assertEquals(List.of(withId(early, first), withId(early, afterRestart)), dao.findByArea(1));
    }

    private static Incident withId(Incident incident, long id) {
        return new Incident(id, incident.areaId(), incident.nodeId(), incident.lat(), incident.lon(),
                incident.address(), incident.district(), incident.reportedAt());
    }
}
