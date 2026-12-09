package com.erp.geo;

/**
 * The Web Mercator projection used by OpenStreetMap tiles.
 *
 * At zoom z the whole world is a square of 256 * 2^z pixels. x grows to the east,
 * y grows to the SOUTH (pixel 0,0 is the north-west corner).
 * The tile containing a pixel is (floor(x / 256), floor(y / 256)).
 */
public final class WebMercator {

    public static final int TILE_SIZE = 256;
    /** The projection is cut at this latitude so that the world is a square. */
    public static final double MAX_LAT = 85.05112878;

    private WebMercator() {}

    public static double worldSize(int zoom) {
        return TILE_SIZE * Math.pow(2, zoom);
    }

    public static double x(double lon, int zoom) {
        return (lon + 180.0) / 360.0 * worldSize(zoom);
    }

    public static double y(double lat, int zoom) {
        double clamped = Math.max(-MAX_LAT, Math.min(MAX_LAT, lat));
        double s = Math.sin(Math.toRadians(clamped));
        return (0.5 - Math.log((1 + s) / (1 - s)) / (4 * Math.PI)) * worldSize(zoom);
    }

    public static double lon(double x, int zoom) {
        return x / worldSize(zoom) * 360.0 - 180.0;
    }

    public static double lat(double y, int zoom) {
        double n = Math.PI * (1 - 2 * y / worldSize(zoom));
        return Math.toDegrees(Math.atan(Math.sinh(n)));
    }

    public static int tileX(double lon, int zoom) {
        return (int) Math.floor(x(lon, zoom) / TILE_SIZE);
    }

    public static int tileY(double lat, int zoom) {
        return (int) Math.floor(y(lat, zoom) / TILE_SIZE);
    }
}
