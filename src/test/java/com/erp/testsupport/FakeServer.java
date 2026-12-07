package com.erp.testsupport;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A tiny web server on this computer that plays the role of Overpass, Nominatim
 * or the tile server in tests. No test ever calls the real APIs.
 *
 * It answers every request with the status and body set by the test, and it
 * remembers every request it received so the test can inspect them.
 */
public final class FakeServer implements AutoCloseable {

    /** One request received by the server. */
    public record Received(String method, String pathAndQuery, String userAgent, String body, long atMillis) {}

    private final HttpServer server;
    private final List<Received> requests = Collections.synchronizedList(new ArrayList<>());
    private volatile int status = 200;
    private volatile byte[] body = new byte[0];

    public FakeServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);   // port 0 = any free port
        server.createContext("/", exchange -> {
            String received = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            requests.add(new Received(exchange.getRequestMethod(), exchange.getRequestURI().toString(),
                    exchange.getRequestHeaders().getFirst("User-Agent"), received, System.currentTimeMillis()));
            byte[] answer = body;
            exchange.sendResponseHeaders(status, answer.length == 0 ? -1 : answer.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(answer);
            }
        });
        server.start();
    }

    public void respondWith(int status, String body) {
        respondWith(status, body.getBytes(StandardCharsets.UTF_8));
    }

    public void respondWith(int status, byte[] body) {
        this.status = status;
        this.body = body;
    }

    /** For example http://127.0.0.1:54321/api/interpreter */
    public URI uri(String path) {
        return URI.create("http://127.0.0.1:" + server.getAddress().getPort() + path);
    }

    public List<Received> requests() {
        return List.copyOf(requests);
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
