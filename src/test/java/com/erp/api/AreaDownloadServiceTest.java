package com.erp.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.erp.core.ApiException;
import com.erp.core.Station;
import com.erp.testsupport.FakeServer;
import com.erp.core.Hospital;
import com.erp.db.Database;
import com.erp.db.JdbcAreaDao;
import com.erp.db.JdbcPoiDao;
import com.erp.testsupport.TestGraphs;
import com.erp.testsupport.SyntheticCity;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class AreaDownloadServiceTest {

    private final Database database = Database.inMemory();
    private final JdbcAreaDao areas = new JdbcAreaDao(database);
    private final JdbcPoiDao pois = new JdbcPoiDao(database);

    @AfterEach
    void closeDatabase() {
        database.close();
    }

    private AreaDownloadService service(FakeServer server) throws IOException {
        RateLimitedHttpClient http = new RateLimitedHttpClient("ERP-Test/1.0",
                new DiskCache(Files.createTempDirectory("erp-cache")), Duration.ZERO);
        return new AreaDownloadService(new OverpassClient(http, server.uri("/api/interpreter")), areas, pois);
    }

    @Test
    void downloadParsesBuildsAndStoresTheArea() throws IOException {
        try (FakeServer server = new FakeServer()) {
            server.respondWith(200, SyntheticCity.osmXml(10, 1));
            AreaDownloadService.LoadedArea loaded = service(server).download("Test town", 33.56, -7.66, 33.59, -7.63);

            assertEquals(100, loaded.graph().nodeCount());          // the island is gone
            assertEquals(3, loaded.hospitals().size());
            assertEquals(3, loaded.stations().size());
            assertEquals(4, loaded.places().size());
            for (Station s : loaded.stations()) {
                assertTrue(s.nodeId() >= 0 && s.nodeId() < 100, "station must be attached to the graph");
            }
            assertEquals("Test town", loaded.area().name());
            assertEquals(33.56, loaded.area().minLat(), 1e-9);
            assertTrue(loaded.area().id() > 0);
            assertTrue(loaded.area().downloadedAt() != null);
        }
    }

    @Test
    void aStoredAreaLoadsAgainWithoutTheServer() throws IOException {
        AreaDownloadService service;
        try (FakeServer server = new FakeServer()) {
            server.respondWith(200, SyntheticCity.osmXml(10, 1));
            service = service(server);
            service.download("Test town", 33.56, -7.66, 33.59, -7.63);
        }
        // The server is stopped: this is offline mode.
        assertEquals(1, service.savedAreas().size());
        AreaDownloadService.LoadedArea again = service.load(service.savedAreas().get(0));
        assertEquals(100, again.graph().nodeCount());
        assertEquals(3, again.hospitals().size());
        assertEquals(3, again.stations().size());
    }

    @Test
    void importingAFileNeedsNoServerAndComputesTheBox() throws IOException {
        Path file = Files.createTempFile("district", ".osm");
        Files.writeString(file, SyntheticCity.osmXml(10, 1));
        try (FakeServer server = new FakeServer()) {
            AreaDownloadService.LoadedArea loaded = service(server).importFile("Sample", file);
            assertEquals(0, server.requests().size());
            assertEquals(100, loaded.graph().nodeCount());
            assertTrue(loaded.area().minLat() < loaded.area().maxLat());
            assertTrue(loaded.area().minLon() < loaded.area().maxLon());
        }
    }

    @Test
    void serverErrorAndEmptyAreaAreReportedAndNothingIsStored() throws IOException {
        try (FakeServer server = new FakeServer()) {
            server.respondWith(429, "");
            AreaDownloadService service = service(server);
            assertThrows(ApiException.class, () -> service.download("x", 1, 2, 3, 4));
            server.respondWith(200, "<osm version='0.6'></osm>");
            IOException e = assertThrows(IOException.class, () -> service.download("y", 5, 6, 7, 8));
            assertTrue(e.getMessage().contains("No road"), e.getMessage());
            assertTrue(service.savedAreas().isEmpty());
        }
    }

    @Test
    void deleteRemovesTheArea() throws IOException {
        try (FakeServer server = new FakeServer()) {
            server.respondWith(200, SyntheticCity.osmXml(6, 1));
            AreaDownloadService service = service(server);
            AreaDownloadService.LoadedArea loaded = service.download("x", 1, 2, 3, 4);
            service.delete(loaded.area());
            assertTrue(service.savedAreas().isEmpty());
        }
    }

    @Test
    void originalPluggableWorkflowStillDownloadsOnceAndReusesItsStore() {
        Map<AreaDownloadService.BoundingBox, AreaDownloadService.AreaData> saved = new HashMap<>();
        AtomicInteger downloads = new AtomicInteger();
        AreaDownloadService.AreaData data = new AreaDownloadService.AreaData(
                TestGraphs.smallGrid(), List.of(), List.of());
        AreaDownloadService legacy = new AreaDownloadService(box -> {
            downloads.incrementAndGet();
            return "<osm/>";
        }, xml -> data, new AreaDownloadService.AreaStore() {
            public boolean isSaved(AreaDownloadService.BoundingBox box) { return saved.containsKey(box); }
            public AreaDownloadService.AreaData load(AreaDownloadService.BoundingBox box) { return saved.get(box); }
            public void save(AreaDownloadService.BoundingBox box, AreaDownloadService.AreaData area) {
                saved.put(box, area);
            }
        });
        AreaDownloadService.BoundingBox box = new AreaDownloadService.BoundingBox(1, 2, 3, 4);
        assertTrue(!legacy.getArea(box).val());
        assertTrue(legacy.getArea(box).val());
        assertEquals(1, downloads.get());
    }

    @Test
    void originalWorkflowKeepsItsOfflineErrorKind() {
        AreaDownloadService legacy = new AreaDownloadService(box -> {
            throw new AreaDownloadService.OsmSource.OfflineException("offline");
        }, xml -> { throw new AssertionError("Must not import while offline"); }, new AreaDownloadService.AreaStore() {
            public boolean isSaved(AreaDownloadService.BoundingBox box) { return false; }
            public AreaDownloadService.AreaData load(AreaDownloadService.BoundingBox box) { throw new AssertionError(); }
            public void save(AreaDownloadService.BoundingBox box, AreaDownloadService.AreaData area) {
                throw new AssertionError();
            }
        });
        AreaDownloadService.AreaDownloadException error = assertThrows(AreaDownloadService.AreaDownloadException.class,
                () -> legacy.getArea(new AreaDownloadService.BoundingBox(1, 2, 3, 4)));
        assertEquals(AreaDownloadService.AreaDownloadException.Kind.OFFLINE, error.kind());
    }

    @Test
    void getAreaAlsoWorksWithThePersistedConstructor() throws IOException {
        try (FakeServer server = new FakeServer()) {
            server.respondWith(200, SyntheticCity.osmXml(6, 1));
            AreaDownloadService service = service(server);
            AreaDownloadService.BoundingBox box = new AreaDownloadService.BoundingBox(1, 2, 3, 4);
            assertTrue(!service.getArea(box).val());
            assertTrue(service.getArea(box).val());
            assertEquals(1, server.requests().size());
        }
    }

    @Test
    void failedPoiStorageDoesNotLeaveASavedArea() throws IOException {
        try (FakeServer server = new FakeServer()) {
            server.respondWith(200, SyntheticCity.osmXml(6, 1));
            RateLimitedHttpClient http = new RateLimitedHttpClient("ERP-Test/1.0",
                    new DiskCache(Files.createTempDirectory("erp-cache")), Duration.ZERO);
            com.erp.core.PoiDao failing = new com.erp.core.PoiDao() {
                public void saveForArea(long id, List<Station> stations, List<Hospital> hospitals) {
                    throw new IllegalStateException("Storage failed");
                }
                public List<Station> findStations(long id) { return List.of(); }
                public List<Hospital> findHospitals(long id) { return List.of(); }
            };
            AreaDownloadService service = new AreaDownloadService(
                    new OverpassClient(http, server.uri("/api/interpreter")), areas, failing);
            assertThrows(IllegalStateException.class, () -> service.download("x", 1, 2, 3, 4));
            assertTrue(areas.findAll().isEmpty());
        }
    }
}
