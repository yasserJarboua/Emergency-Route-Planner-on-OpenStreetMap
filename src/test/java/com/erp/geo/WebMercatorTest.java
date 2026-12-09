package com.erp.geo;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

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
        assertEquals(0, WebMercator.y(WebMercator.MAX_LAT, 0), 1e-6);      // north is at the top
        assertEquals(256, WebMercator.y(-WebMercator.MAX_LAT, 0), 1e-6);
    }

    @Test
    void knownTileOfCasablanca() {
        // Casablanca (33.5731, -7.5898) at zoom 12 is in tile x=1961, y=1642
        // (formula of the OpenStreetMap wiki "Slippy map tilenames").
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
}
