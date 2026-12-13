package com.erp.ui;
import static org.junit.jupiter.api.Assertions.*;

import com.erp.algo.Dijkstra;
import com.erp.api.AreaDownloadService;
import com.erp.api.DiskCache;
import com.erp.api.NominatimClient;
import com.erp.api.OverpassClient;
import com.erp.api.RateLimitedHttpClient;
import com.erp.core.Edge;
import com.erp.core.HttpFetcher;
import com.erp.core.Incident;
import com.erp.core.Route;
import com.erp.core.SearchObserver;
import com.erp.db.Database;
import com.erp.db.JdbcAreaDao;
import com.erp.db.JdbcIncidentDao;
import com.erp.db.JdbcPoiDao;
import com.erp.db.ReportQueries;
import com.erp.dispatch.AmbulanceFleet;
import com.erp.dispatch.DirectionsBuilder;
import com.erp.dispatch.DispatchDecision;
import com.erp.dispatch.DispatchEngine;
import com.erp.dispatch.DispatchService;
import com.erp.dispatch.SimulatedClock;
import com.erp.overlay.ScenarioOverlay;
import com.erp.testsupport.FakeServer;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class AcceptanceScenariosTest{
    static final HttpFetcher NO_HTTP = new HttpFetcher() {
        public byte[] get(URI uri) { throw new AssertionError("Offline reload must not call HTTP"); }
        public byte[] postForm(URI uri, String body) { throw new AssertionError("Offline reload must not call HTTP"); }
    };

    @Test
    void scenario1DownloadSaveAndReopenRoadsAndHospitalsOffline() throws Exception {
        Path file = Files.createTempDirectory("erp-acceptance").resolve("erp.db");
        AreaDownloadService.LoadedArea downloaded;
        try (FakeServer server = new FakeServer(); Database database = Database.open(file)) {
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
        try (Database database = Database.open(file)) {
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

    @Test
    void scenarios2and3DispatchToAnAddressThenCloseAStreetOnTheRoute() throws Exception {
        try (Database database = Database.inMemory(); FakeServer server = new FakeServer()) {
            AreaDownloadService areas = new AreaDownloadService(
                    new OverpassClient(NO_HTTP, URI.create("http://127.0.0.1/unused")),
                    new JdbcAreaDao(database), new JdbcPoiDao(database));
            AreaDownloadService.LoadedArea area = areas.importFile("Sample", Path.of("data", "district.osm"));
            server.respondWith(200, Files.readString(Path.of("src", "test", "resources", "fake-server",
                    "nominatim-search.xml")));
            RateLimitedHttpClient http = new RateLimitedHttpClient("ERP-Test/1.0",
                    new DiskCache(Files.createTempDirectory("erp-cache")), Duration.ZERO);
            NominatimClient.Place place = new NominatimClient(http, server.uri("/search"))
                    .search("Boulevard Zerktouni", 1).get(0);
            assertTrue(server.requests().get(0).pathAndQuery().contains("q=Boulevard+Zerktouni"));

            SimulatedClock clock = new SimulatedClock(Instant.parse("2026-01-01T08:00:00Z"));
            AmbulanceFleet fleet = new AmbulanceFleet(clock, AmbulanceFleet.ambulancesAt(area.stations(), 1));
            ScenarioOverlay overlay = new ScenarioOverlay();
            DispatchEngine engine = new DispatchEngine(area.graph(), overlay, fleet, area.hospitals(),
                    Duration.ofMinutes(10));
            JdbcIncidentDao incidents = new JdbcIncidentDao(database);
            DispatchService dispatch = new DispatchService(engine, incidents, clock, area.area().id());

            int patient = area.graph().nearestNode(place.lat(), place.lon());
            DispatchDecision decision = dispatch.report(patient, place.lat(), place.lon(),
                    place.displayName(), "Maarif").orElseThrow();
            assertFalse(decision.toPatient().edges().isEmpty());
            assertEquals(patient, decision.toPatient().edges().get(decision.toPatient().edges().size() - 1).to());
            assertTrue(decision.hasHospital());
            assertTrue(new DirectionsBuilder(area.graph()).build(decision.toPatient()).get(0).text()
                    .startsWith("Head "));
            List<Incident> logged = incidents.findByArea(area.area().id());
            assertEquals(1, logged.size());
            assertEquals(place.displayName(), logged.get(0).address());
            assertEquals(1, new ReportQueries(database).averageResponseByDistrict(area.area().id()).size());

            Edge onRoute = decision.toPatient().edges().get(decision.toPatient().edges().size() / 2);
            overlay.closeStreet(area.graph(), onRoute);
            Route detour = new Dijkstra().find(area.graph(), overlay, decision.ambulance().nodeId(), patient,
                    SearchObserver.NONE);
            assertTrue(detour.found());
            assertTrue(detour.edges().stream().noneMatch(overlay::isClosed));
            assertTrue(detour.totalSeconds() > decision.toPatient().totalSeconds());

            DispatchDecision afterClosure = dispatch.report(patient, place.lat(), place.lon(),
                    place.displayName(), "Maarif").orElseThrow();
            assertTrue(afterClosure.toPatient().edges().stream().noneMatch(overlay::isClosed));
            assertTrue(!afterClosure.hasHospital()
                    || afterClosure.toHospital().edges().stream().noneMatch(overlay::isClosed));
        }
    }
}
