package com.erp.geo;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class WebMercatorTest {

    @Test
    void worldIsOneTileAtZoomZeroAndDoublesWithEachZoom() {
        assertEquals(256, WebMercator.worldSize(0), 1e-9);
        assertEquals(512, WebMercator.worldSize(1), 1e-9);
        assertEquals(256 * 4096, WebMercator.worldSize(12), 1e-9);
    }

    @Test
    void latitudeZeroLongitudeZeroIsTheCentreOfTheWorld() {
        assertEquals(128, WebMercator.x(0, 0), 1e-9);
        assertEquals(128, WebMercator.y(0, 0), 1e-9);
    }

    @Test
    void cornersOfTheWorld() {
        assertEquals(0, WebMercator.x(-180, 0), 1e-9);
        assertEquals(256, WebMercator.x(180, 0), 1e-9);
        assertEquals(0, WebMercator.y(WebMercator.MAX_LAT, 0), 1e-6);
        assertEquals(256, WebMercator.y(-WebMercator.MAX_LAT, 0), 1e-6);
    }

    @Test
    void knownTileOfCasablanca() {
        assertEquals(1961, WebMercator.tileX(-7.5898, 12));
        assertEquals(1642, WebMercator.tileY(33.5731, 12));
    }

    @Test
    void projectingThenUnprojectingGivesThePointBack() {
        for (int zoom : new int[] {0, 5, 12, 18}) {
            double x = WebMercator.x(-7.5898, zoom);
            double y = WebMercator.y(33.5731, zoom);
            assertEquals(-7.5898, WebMercator.lon(x, zoom), 1e-9);
            assertEquals(33.5731, WebMercator.lat(y, zoom), 1e-9);
        }
    }

    @ParameterizedTest(name = "latitude {0}")
    @ValueSource(doubles = {85.05112878, 85.1, 89.9, 90})
    void latitudesAtOrBeyondTheLimitAreDrawnOnTheTopOrBottomEdge(double lat) {
        assertEquals(0, WebMercator.y(lat, 3), 1e-3);
        assertEquals(WebMercator.worldSize(3), WebMercator.y(-lat, 3), 1e-3);
    }

    @ParameterizedTest(name = "zoom {0}")
    @ValueSource(ints = {0, 1, 10, 19})
    void tilesAtTheEdgesOfTheWorldStayInsideTheGrid(int zoom) {
        int last = (1 << zoom) - 1;
        assertEquals(0, WebMercator.tileX(-180, zoom));
        assertEquals(last, WebMercator.tileX(180, zoom));
        assertEquals(0, WebMercator.tileY(WebMercator.MAX_LAT, zoom));
        assertEquals(last, WebMercator.tileY(-WebMercator.MAX_LAT, zoom));
    }
}
