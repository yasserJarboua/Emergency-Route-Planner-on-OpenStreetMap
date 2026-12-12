package com.erp.api;

import com.erp.core.ApiException;
import com.erp.testsupport.FakeServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NominatimClientTest {
    private FakeServer server;
    private NominatimClient client;

    @BeforeEach
    void startFakeServer(@TempDir Path cache) throws IOException {
        server = new FakeServer();
        try (InputStream in = getClass().getResourceAsStream("/fake-server/nominatim-search.xml")) {
            server.respondWith(200, in.readAllBytes());
        }
        var http = new RateLimitedHttpClient("ERP-Test/1.0", new DiskCache(cache), Duration.ZERO);
        client = new NominatimClient(http, server.uri("/search"));
    }

    @AfterEach
    void stopFakeServer() {
        server.close();
    }

    @Test
    void buildsTheSearchRequestWithAnEncodedAddress() throws Exception {
        client.search("Boulevard Zerktouni, Casablanca", 5);

        FakeServer.Received request = server.requests().get(0);
        assertEquals("GET", request.method());
        assertEquals("/search?q=Boulevard+Zerktouni%2C+Casablanca&format=xml&limit=5", request.pathAndQuery());
    }

    @Test
    void limitsTheSearchToTheDownloadedArea() throws Exception {
        client.search("hopital", 3, new NominatimClient.Bounds(33.57, -7.63, 33.59, -7.61));

        assertEquals("/search?q=hopital&format=xml&limit=3&viewbox=-7.6300000,33.5900000,-7.6100000,33.5700000&bounded=1",
                server.requests().get(0).pathAndQuery());
    }

    @Test
    void readsThePlacesOfTheAnswer() throws Exception {
        List<NominatimClient.Place> places = client.search("boulevard zerktouni casablanca", 5);

        assertEquals(List.of(
                new NominatimClient.Place("Boulevard Zerktouni, Maarif, Casablanca, Maroc", 33.58475, -7.62431),
                new NominatimClient.Place("Café Zerktouni, Boulevard Zerktouni, Casablanca, Maroc",
                        33.58905, -7.63005)), places);
    }

    @Test
    void anAddressThatIsNotFoundGivesNoPlaces() throws Exception {
        server.respondWith(200, "<searchresults/>");

        assertTrue(client.search("nowhere", 5).isEmpty());
    }

    @Test
    void reportsServerErrorsClearly() {
        server.respondWith(503, "Service Unavailable");
        ApiException error = assertThrows(ApiException.class, () -> client.search("Maarif", 5));
        assertEquals(503, error.statusCode());
    }

    @Test
    void reportsAnAnswerThatIsNotNominatimXml() {
        server.respondWith(200, "<html><body>Rate limited</body></html>");

        IOException error = assertThrows(IOException.class, () -> client.search("Maarif", 5));
        assertTrue(error.getMessage().contains("searchresults"));
    }

    @Test
    void rejectsAnEmptyAddressWithoutCallingTheServer() {
        assertThrows(IllegalArgumentException.class, () -> client.search("  ", 5));
        assertThrows(IllegalArgumentException.class, () -> client.search("Maarif", 0));
        assertTrue(server.requests().isEmpty());
    }
}
