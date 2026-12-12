package com.erp.ui;

import static org.junit.jupiter.api.Assertions.*;

import com.erp.api.AreaDownloadService;
import com.erp.api.DiskCache;
import com.erp.api.OverpassClient;
import com.erp.api.RateLimitedHttpClient;
import com.erp.core.HttpFetcher;
import com.erp.db.Database;
import com.erp.db.JdbcAreaDao;
import com.erp.db.JdbcPoiDao;
import com.erp.testsupport.FakeServer;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** P1's ZIP acceptance scenario, using the real sample and SQLite rather than stand-in DAOs. */
class AcceptanceScenariosTest {
    static final HttpFetcher NO_HTTP = new HttpFetcher() {
        public byte[] get(URI uri) { throw new AssertionError("Offline reload must not call HTTP"); }
        public byte[] postForm(URI uri, String body) { throw new AssertionError("Offline reload must not call HTTP"); }
    };

    @Test
    void scenario1DownloadSaveAndReopenRoadsAndHospitalsOffline() throws Exception {
        Path file = Files.createTempDirectory("erp-acceptance").resolve("erp.db");
        AreaDownloadService.LoadedArea downloaded;
        try (FakeServer server = new FakeServer(); Database database = new Database(file)) {
            server.respondWith(200, Files.readString(Path.of("data", "district.osm")));
            RateLimitedHttpClient http = new RateLimitedHttpClient("ERP-Test/1.0",
                    new DiskCache(Files.createTempDirectory("erp-cache")), Duration.ZERO);
            AreaDownloadService service = new AreaDownloadService(
                    new OverpassClient(http, server.uri("/api/interpreter")),
                    new JdbcAreaDao(database), new JdbcPoiDao(database));
            downloaded = service.download("Sample district", 33.56, -7.65, 33.60, -7.61);
            assertEquals(1, server.requests().size());
            assertEquals("POST", server.requests().get(0).method());
            assertTrue(downloaded.graph().nodeCount() > 100);
            assertFalse(downloaded.hospitals().isEmpty());
            assertFalse(downloaded.stations().isEmpty());
            assertTrue(downloaded.hospitals().stream().allMatch(h -> h.nodeId() >= 0
                    && h.nodeId() < downloaded.graph().nodeCount()));
        }
        try (Database database = new Database(file)) {
            AreaDownloadService offline = new AreaDownloadService(
                    new OverpassClient(NO_HTTP, URI.create("http://127.0.0.1/unused")),
                    new JdbcAreaDao(database), new JdbcPoiDao(database));
            AreaDownloadService.LoadedArea loaded = offline.load(offline.savedAreas().get(0));
            assertEquals(downloaded.area(), loaded.area());
            assertEquals(downloaded.graph().nodeCount(), loaded.graph().nodeCount());
            assertEquals(downloaded.graph().edgeCount(), loaded.graph().edgeCount());
            assertEquals(Set.copyOf(downloaded.hospitals()), Set.copyOf(loaded.hospitals()));
            assertEquals(Set.copyOf(downloaded.stations()), Set.copyOf(loaded.stations()));
        }
    }

    @Test
    void scenario1ImportsTheSampleWithoutAnyServer() throws Exception {
        try (Database database = Database.inMemory()) {
            AreaDownloadService service = new AreaDownloadService(
                    new OverpassClient(NO_HTTP, URI.create("http://127.0.0.1/unused")),
                    new JdbcAreaDao(database), new JdbcPoiDao(database));
            AreaDownloadService.LoadedArea loaded = service.importFile("Sample", Path.of("data", "district.osm"));
            assertTrue(loaded.graph().nodeCount() > 100);
            assertFalse(loaded.hospitals().isEmpty());
            assertEquals(1, service.savedAreas().size());
        }
    }
}
