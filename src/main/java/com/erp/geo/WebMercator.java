package com.erp.geo;

public final class WebMercator {

    public static final int TILE_SIZE = 256;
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
        return insideGrid(Math.floor(x(lon, zoom) / TILE_SIZE), zoom);
    }

    public static int tileY(double lat, int zoom) {
        return insideGrid(Math.floor(y(lat, zoom) / TILE_SIZE), zoom);
    }

    private static int insideGrid(double tile, int zoom) {
        int last = (1 << zoom) - 1;
        return (int) Math.max(0, Math.min(last, tile));
    }
}
