package com.erp.db;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.erp.algo.Dijkstra;
import com.erp.core.Area;
import com.erp.core.Edge;
import com.erp.core.GraphOverlay;
import com.erp.core.RoadGraph;
import com.erp.core.Route;
import com.erp.core.SearchObserver;
import com.erp.osm.GraphBuilder;
import com.erp.osm.OsmParser;
import com.erp.testsupport.TestGraphs;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class JdbcAreaDaoTest {

    private static final Instant DOWNLOADED = Instant.parse("2026-11-16T20:59:00Z");

    private static Area area(String name, Instant at) {
        return new Area(0, name, 33.56, -7.65, 33.59, -7.61, at);
    }

    @Test
    void savedGraphComesBackIdentical() {
        try (Database db = Database.inMemory()) {
            JdbcAreaDao dao = new JdbcAreaDao(db);
            RoadGraph original = TestGraphs.oneWayTrap();
            long id = dao.save(area("Trap", DOWNLOADED), original);

            RoadGraph loaded = dao.loadGraph(id).orElseThrow();
            assertEquals(original.nodeCount(), loaded.nodeCount());
            assertEquals(original.edgeCount(), loaded.edgeCount());
            for (int n = 0; n < original.nodeCount(); n++) {
                assertEquals(original.lat(n), loaded.lat(n), 1e-12);
                assertEquals(original.lon(n), loaded.lon(n), 1e-12);
                assertEquals(original.outgoing(n), loaded.outgoing(n));     // same ids, times and names
            }
            assertEquals(TestGraphs.A_to_patient_sec, new Dijkstra().find(loaded, GraphOverlay.EMPTY,
                    TestGraphs.Ambulance_A, TestGraphs.Patient, SearchObserver.NONE).totalSeconds(), 1e-9);
        }
    }

    @Test
    void savedAreaAndRouteSurviveClosingAndReopeningTheDatabase() throws IOException {
        Path file = Files.createTempDirectory("erp-area-store").resolve("areas.db");
        RoadGraph original = TestGraphs.oneWayTrap();
        Route expected = new Dijkstra().find(original, GraphOverlay.EMPTY,
                TestGraphs.Ambulance_A, TestGraphs.Patient, SearchObserver.NONE);
        long id;
        try (Database db = new Database(file)) {
            id = new JdbcAreaDao(db).save(area("Saved district", DOWNLOADED), original);
        }
        try (Database db = new Database(file)) {
            JdbcAreaDao dao = new JdbcAreaDao(db);
            assertEquals(List.of(new Area(id, "Saved district", 33.56, -7.65, 33.59, -7.61, DOWNLOADED)),
                    dao.findAll());
            RoadGraph loaded = dao.loadGraph(id).orElseThrow();
            Route actual = new Dijkstra().find(loaded, GraphOverlay.EMPTY,
                    TestGraphs.Ambulance_A, TestGraphs.Patient, SearchObserver.NONE);
            assertEquals(expected.edges(), actual.edges());
            assertEquals(expected.totalSeconds(), actual.totalSeconds(), 1e-9);
        }
    }

    @Test
    void downloadDateIsRecordedAndNewestAreaComesFirst() {
        try (Database db = Database.inMemory()) {
            JdbcAreaDao dao = new JdbcAreaDao(db);
            dao.save(area("Old", DOWNLOADED.minusSeconds(3600)), TestGraphs.smallGrid());
            dao.save(area("New", DOWNLOADED), TestGraphs.smallGrid());
            List<Area> areas = dao.findAll();
            assertEquals(2, areas.size());
            assertEquals("New", areas.get(0).name());
            assertEquals(DOWNLOADED, areas.get(0).downloadedAt());
            assertEquals(33.56, areas.get(0).minLat(), 1e-12);
            assertTrue(areas.get(0).id() != areas.get(1).id());
        }
    }

    @Test
    void wholeDistrictIsImportedInBatches() throws Exception {
        try (Database db = Database.inMemory()) {
            JdbcAreaDao dao = new JdbcAreaDao(db);
            RoadGraph district = districtGraph();
            long start = System.currentTimeMillis();
            long id = dao.save(area("District", DOWNLOADED), district);
            long millis = System.currentTimeMillis() - start;

            try (Statement st = db.connection().createStatement();
                 ResultSet rs = st.executeQuery("SELECT (SELECT COUNT(*) FROM nodes), (SELECT COUNT(*) FROM edges)")) {
                rs.next();
                assertEquals(district.nodeCount(), rs.getInt(1));
                assertEquals(district.edgeCount(), rs.getInt(2));
            }
            assertTrue(millis < 20_000, "import took " + millis + " ms: are the inserts batched in one transaction?");
            assertEquals(district.edgeCount(), dao.loadGraph(id).orElseThrow().edgeCount());
        }
    }

    @Test
    void unknownAreaHasNoGraphAndDeleteRemovesEverything() throws Exception {
        try (Database db = Database.inMemory()) {
            JdbcAreaDao dao = new JdbcAreaDao(db);
            assertTrue(dao.loadGraph(999).isEmpty());
            long id = dao.save(area("Gone", DOWNLOADED), TestGraphs.smallGrid());
            dao.delete(id);
            assertTrue(dao.findAll().isEmpty());
            assertTrue(dao.loadGraph(id).isEmpty());
            try (Statement st = db.connection().createStatement();
                 ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM edges")) {
                rs.next();
                assertEquals(0, rs.getInt(1));                 // ON DELETE CASCADE did its work
            }
        }
    }

    @Test
    void edgeOrderDoesNotMatterForTheIds() {
        try (Database db = Database.inMemory()) {
            JdbcAreaDao dao = new JdbcAreaDao(db);
            RoadGraph original = TestGraphs.smallGrid();
            RoadGraph loaded = dao.loadGraph(dao.save(area("Grid", DOWNLOADED), original)).orElseThrow();
            for (int n = 0; n < original.nodeCount(); n++) {
                for (Edge e : original.outgoing(n)) {
                    assertTrue(loaded.outgoing(n).contains(e));
                }
            }
        }
    }

    private static RoadGraph districtGraph() throws IOException {
        try (InputStream input = Files.newInputStream(Path.of("data", "district.osm"))) {
            return GraphBuilder.build(OsmParser.parse(input));
        }
    }
}
