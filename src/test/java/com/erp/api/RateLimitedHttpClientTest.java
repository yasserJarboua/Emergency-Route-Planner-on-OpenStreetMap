package com.erp.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.erp.core.ApiException;
import com.erp.testsupport.FakeServer;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class RateLimitedHttpClientTest {

    private FakeServer server;
    private Path cacheFolder;

    @BeforeEach
    void start() throws IOException {
        server = new FakeServer();
        cacheFolder = Files.createTempDirectory("erp-cache");
    }

    @AfterEach
    void stop() {
        server.close();
    }

    private RateLimitedHttpClient client(Duration interval) {
        return new RateLimitedHttpClient("ERP-Test/1.0 (test@example.org)", new DiskCache(cacheFolder), interval);
    }

    @Test
    void sendsTheIdentifyingUserAgent() throws IOException {
        server.respondWith(200, "hello");
        byte[] answer = client(Duration.ZERO).get(server.uri("/tile/1/2/3.png"));
        assertEquals("hello", new String(answer, StandardCharsets.UTF_8));
        FakeServer.Received request = server.requests().get(0);
        assertEquals("GET", request.method());
        assertEquals("/tile/1/2/3.png", request.pathAndQuery());
        assertEquals("ERP-Test/1.0 (test@example.org)", request.userAgent());
    }

    @Test
    void postSendsTheFormBody() throws IOException {
        server.respondWith(200, "<osm/>");
        client(Duration.ZERO).postForm(server.uri("/api/interpreter"), "data=abc");
        FakeServer.Received request = server.requests().get(0);
        assertEquals("POST", request.method());
        assertEquals("data=abc", request.body());
    }

    @Test
    void atMostOneRequestPerSecond() throws IOException {
        server.respondWith(200, "x");
        RateLimitedHttpClient client = client(Duration.ofSeconds(1));
        client.get(server.uri("/a"));
        client.get(server.uri("/b"));
        client.get(server.uri("/c"));
        assertEquals(3, server.requests().size());
        long firstGap = server.requests().get(1).atMillis() - server.requests().get(0).atMillis();
        long secondGap = server.requests().get(2).atMillis() - server.requests().get(1).atMillis();
        // 950 instead of 1000: the server writes down the arrival time, a few ms after the departure.
        assertTrue(firstGap >= 950, "gap between requests 1 and 2 was " + firstGap + " ms");
        assertTrue(secondGap >= 950, "gap between requests 2 and 3 was " + secondGap + " ms");
    }

    @Test
    void cachedAnswerIsReusedWithoutANewRequest() throws IOException {
        server.respondWith(200, "first");
        URI uri = server.uri("/search?q=maarif");
        assertEquals("first", new String(client(Duration.ZERO).get(uri), StandardCharsets.UTF_8));
        server.respondWith(200, "second");
        // A NEW client with the same cache folder: like restarting the application.
        assertEquals("first", new String(client(Duration.ZERO).get(uri), StandardCharsets.UTF_8));
        assertEquals(1, server.requests().size());
    }

    @Test
    void cachedAnswerIsImmediateEvenWithTheRateLimit() throws IOException {
        server.respondWith(200, "x");
        RateLimitedHttpClient client = client(Duration.ofSeconds(5));
        client.get(server.uri("/a"));
        long before = System.currentTimeMillis();
        client.get(server.uri("/a"));
        assertTrue(System.currentTimeMillis() - before < 1000, "a cached answer must not wait");
    }

    @Test
    void differentPostBodiesAreCachedSeparately() throws IOException {
        server.respondWith(200, "x");
        RateLimitedHttpClient client = client(Duration.ZERO);
        client.postForm(server.uri("/api"), "data=one");
        client.postForm(server.uri("/api"), "data=two");
        client.postForm(server.uri("/api"), "data=one");
        assertEquals(2, server.requests().size());
    }

    @Test
    void serverErrorIsReportedClearlyAndNotCached() throws IOException {
        server.respondWith(503, "busy");
        URI uri = server.uri("/api/interpreter");
        ApiException e = assertThrows(ApiException.class, () -> client(Duration.ZERO).get(uri));
        assertEquals(503, e.statusCode());
        assertTrue(e.getMessage().contains("503"), e.getMessage());
        assertTrue(e.getMessage().contains("127.0.0.1"), e.getMessage());
        // The error was not stored: the next call asks the server again and succeeds.
        server.respondWith(200, "ok");
        assertEquals("ok", new String(client(Duration.ZERO).get(uri), StandardCharsets.UTF_8));
    }

    @Test
    void tooManyRequestsHasItsOwnMessage() {
        server.respondWith(429, "");
        ApiException e = assertThrows(ApiException.class, () -> client(Duration.ZERO).get(server.uri("/x")));
        assertEquals(429, e.statusCode());
        assertTrue(e.getMessage().contains("too many requests"), e.getMessage());
    }

    @Test
    void unreachableServerIsReportedClearly() {
        URI uri = server.uri("/x");
        server.close();                                        // nobody listens on that port any more
        ApiException e = assertThrows(ApiException.class, () -> client(Duration.ZERO).get(uri));
        assertEquals(0, e.statusCode());
        assertTrue(e.getMessage().contains("Cannot reach"), e.getMessage());
    }
}
