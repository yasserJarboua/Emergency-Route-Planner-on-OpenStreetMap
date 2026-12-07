package com.erp.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.erp.core.ApiException;
import com.erp.testsupport.FakeServer;
import java.io.IOException;
import java.nio.file.Files;
import java.time.Duration;
import org.junit.jupiter.api.Test;

class TileLoaderTest {

    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 1, 2, 3};

    private static RateLimitedHttpClient http() throws IOException {
        return new RateLimitedHttpClient("ERP-Test/1.0", new DiskCache(Files.createTempDirectory("erp-cache")),
                Duration.ZERO);
    }

    @Test
    void asksForZoomColumnRow() throws IOException {
        try (FakeServer server = new FakeServer()) {
            server.respondWith(200, PNG);
            TileLoader loader = new TileLoader(http(), "http://127.0.0.1:" + server.uri("/").getPort() + "/{z}/{x}/{y}.png");
            byte[] tile = loader.tile(12, 1961, 1642);
            assertEquals(PNG.length, tile.length);
            assertEquals("/12/1961/1642.png", server.requests().get(0).pathAndQuery());
        }
    }

    @Test
    void defaultTemplateIsTheOpenStreetMapTileServer() {
        TileLoader loader = new TileLoader(null, TileLoader.DEFAULT_TEMPLATE);
        assertEquals("https://tile.openstreetmap.org/12/1961/1642.png", loader.url(12, 1961, 1642).toString());
    }

    @Test
    void sameTileIsDownloadedOnlyOnce() throws IOException {
        try (FakeServer server = new FakeServer()) {
            server.respondWith(200, PNG);
            TileLoader loader = new TileLoader(http(), "http://127.0.0.1:" + server.uri("/").getPort() + "/{z}/{x}/{y}.png");
            loader.tile(3, 1, 2);
            loader.tile(3, 1, 2);
            loader.tile(3, 2, 2);
            assertEquals(2, server.requests().size());
        }
    }

    @Test
    void missingTileIsReported() throws IOException {
        try (FakeServer server = new FakeServer()) {
            server.respondWith(404, "");
            TileLoader loader = new TileLoader(http(), "http://127.0.0.1:" + server.uri("/").getPort() + "/{z}/{x}/{y}.png");
            assertEquals(404, assertThrows(ApiException.class, () -> loader.tile(3, 1, 2)).statusCode());
        }
    }
}
