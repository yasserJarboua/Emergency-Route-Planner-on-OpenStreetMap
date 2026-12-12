package com.erp.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.erp.core.ApiException;
import com.erp.testsupport.FakeServer;
import java.io.IOException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.Duration;
import org.junit.jupiter.api.Test;

class OverpassClientTest {

    private static RateLimitedHttpClient http() throws IOException {
        return new RateLimitedHttpClient("ERP-Test/1.0", new DiskCache(Files.createTempDirectory("erp-cache")),
                Duration.ZERO);
    }

    @Test
    void queryAsksForRoadsHospitalsStationsAndDistrictsInTheBox() {
        String q = OverpassClient.query(33.565, -7.65, 33.59, -7.615);
        assertTrue(q.startsWith("[out:xml]"));
        assertTrue(q.contains("way[\"highway\"](33.565000,-7.650000,33.590000,-7.615000);"), q);
        assertTrue(q.contains("node[\"amenity\"=\"hospital\"](33.565000,"), q);
        assertTrue(q.contains("way[\"amenity\"=\"hospital\"]"), q);
        assertTrue(q.contains("node[\"emergency\"=\"ambulance_station\"]"), q);
        assertTrue(q.contains("node[\"place\"~\"suburb|neighbourhood|quarter\"]"), q);
        assertTrue(q.endsWith("(._;>;);out body;"), q);
    }

    @Test
    void requestIsAPostOfTheEncodedQuery() throws IOException {
        try (FakeServer server = new FakeServer()) {
            server.respondWith(200, "<osm version='0.6'/>");
            OverpassClient client = new OverpassClient(http(), server.uri("/api/interpreter"));
            byte[] xml = client.downloadArea(33.565, -7.65, 33.59, -7.615);

            assertEquals("<osm version='0.6'/>", new String(xml, StandardCharsets.UTF_8));
            FakeServer.Received request = server.requests().get(0);
            assertEquals("POST", request.method());
            assertEquals("/api/interpreter", request.pathAndQuery());
            assertTrue(request.body().startsWith("data="));
            String decoded = URLDecoder.decode(request.body().substring(5), StandardCharsets.UTF_8);
            assertEquals(OverpassClient.query(33.565, -7.65, 33.59, -7.615), decoded);
        }
    }

    @Test
    void sameAreaIsDownloadedOnlyOnce() throws IOException {
        try (FakeServer server = new FakeServer()) {
            server.respondWith(200, "<osm/>");
            OverpassClient client = new OverpassClient(http(), server.uri("/api/interpreter"));
            client.downloadArea(33.5, -7.6, 33.6, -7.5);
            client.downloadArea(33.5, -7.6, 33.6, -7.5);
            assertEquals(1, server.requests().size());
        }
    }

    @Test
    void overloadedServerIsReported() throws IOException {
        try (FakeServer server = new FakeServer()) {
            server.respondWith(504, "timeout");
            OverpassClient client = new OverpassClient(http(), server.uri("/api/interpreter"));
            ApiException e = assertThrows(ApiException.class, () -> client.downloadArea(33.5, -7.6, 33.6, -7.5));
            assertEquals(504, e.statusCode());
        }
    }

    @Test
    void runtimeErrorInsideASuccessfulAnswerIsReportedAndNotCached() throws IOException {
        try (FakeServer server = new FakeServer()) {
            server.respondWith(200, "<osm version='0.6'><remark> runtime error: Query timed out in \"query\" "
                    + "at line 1 after 91 seconds. </remark></osm>");
            OverpassClient client = new OverpassClient(http(), server.uri("/api/interpreter"));
            ApiException e = assertThrows(ApiException.class, () -> client.downloadArea(33.5, -7.6, 33.6, -7.5));
            assertEquals(504, e.statusCode());

            server.respondWith(200, "<osm/>");
            byte[] xml = client.downloadArea(33.5, -7.6, 33.6, -7.5);
            assertEquals("<osm/>", new String(xml, StandardCharsets.UTF_8));
            assertEquals(2, server.requests().size());
        }
    }
}
