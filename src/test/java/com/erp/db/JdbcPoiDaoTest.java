package com.erp.db;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.erp.core.Area;
import com.erp.core.Hospital;
import com.erp.core.Place;
import com.erp.core.Station;
import com.erp.testsupport.TestGraphs;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class JdbcPoiDaoTest {

    private static long newArea(Database db, String name) {
        return new JdbcAreaDao(db).save(new Area(0, name, 0, 0, 1, 1, Instant.parse("2026-11-16T08:00:00Z")),
                TestGraphs.smallGrid());
    }

    @Test
    void stationsHospitalsAndPlacesComeBackAsSaved() {
        try (Database db = Database.inMemory()) {
            long area = newArea(db, "A");
            JdbcPoiDao dao = new JdbcPoiDao(db);
            List<Station> stations = List.of(new Station(11, "Station Est", 33.59, -7.62, 3),
                    new Station(-12, "", 33.60, -7.61, 7));
            List<Hospital> hospitals = List.of(new Hospital(21, "CHU Ibn Rochd", 33.58, -7.62, 8));
            List<Place> places = List.of(new Place("Maarif", 33.58, -7.63));
            dao.saveForArea(area, stations, hospitals);
            dao.savePlaces(area, places);

            assertEquals(List.of(stations.get(1), stations.get(0)), dao.findStations(area));   // ordered by id
            assertEquals(hospitals, dao.findHospitals(area));
            assertEquals(places, dao.places(area));
        }
    }

    @Test
    void eachAreaHasItsOwnPointsAndDeletingTheAreaRemovesThem() {
        try (Database db = Database.inMemory()) {
            long first = newArea(db, "A");
            long second = newArea(db, "B");
            JdbcPoiDao dao = new JdbcPoiDao(db);
            dao.saveForArea(first, List.of(new Station(1, "S", 0, 0, 0)), List.of());
            dao.saveForArea(second, List.of(), List.of(new Hospital(1, "H", 0, 0, 0)));

            assertEquals(1, dao.findStations(first).size());
            assertTrue(dao.findStations(second).isEmpty());
            assertTrue(dao.findHospitals(first).isEmpty());

            new JdbcAreaDao(db).delete(first);
            assertTrue(dao.findStations(first).isEmpty());
            assertEquals(1, dao.findHospitals(second).size());
        }
    }

    @Test
    void originalSaveForAreaContractReplacesBothLists() {
        try (Database db = Database.inMemory()) {
            long area = newArea(db, "A");
            JdbcPoiDao dao = new JdbcPoiDao(db);
            dao.saveForArea(area, List.of(new Station(1, "Old", 0, 0, 0)),
                    List.of(new Hospital(2, "Old hospital", 0, 0, 0)));
            Station replacement = new Station(3, "New", 0, 0, 0);
            dao.saveForArea(area, List.of(replacement), List.of());
            assertEquals(List.of(replacement), dao.findStations(area));
            assertTrue(dao.findHospitals(area).isEmpty());
        }
    }

    @Test
    void failedReplacementRestoresThePreviousPoints() {
        try (Database db = Database.inMemory()) {
            long area = newArea(db, "A");
            JdbcPoiDao dao = new JdbcPoiDao(db);
            Station original = new Station(1, "Original", 0, 0, 0);
            dao.saveForArea(area, List.of(original), List.of());
            assertThrows(DataAccessException.class, () -> dao.saveForArea(area,
                    List.of(new Station(2, "Replacement", 0, 0, 0)),
                    List.of(new Hospital(3, null, 0, 0, 0))));
            assertEquals(List.of(original), dao.findStations(area));
            assertTrue(dao.findHospitals(area).isEmpty());
        }
    }

    @Test
    void aCallerCanRollBackPoiWritesInItsOwnTransaction() throws Exception {
        try (Database db = Database.inMemory()) {
            long area = newArea(db, "A");
            JdbcPoiDao dao = new JdbcPoiDao(db);
            db.connection().setAutoCommit(false);
            dao.saveForArea(area, List.of(new Station(1, "Temporary", 0, 0, 0)), List.of());
            db.connection().rollback();
            assertTrue(dao.findStations(area).isEmpty());
        }
    }
}
