package com.erp.ui.map;

import com.erp.core.Viewport;
import com.erp.geo.WebMercator;

/**
 * The part of the world shown on the screen: a centre, a zoom level and a size in pixels.
 *
 * Web Mercator gives every position a pixel in the "world picture" of the current
 * zoom. A screen pixel is the world pixel minus the world pixel of the centre,
 * plus half the screen (so the centre lands in the middle).
 */
public final class MercatorViewport implements Viewport {

    public static final int MIN_ZOOM = 3;
    public static final int MAX_ZOOM = 19;

    private double centerLat = 33.5731;     // Casablanca
    private double centerLon = -7.5898;
    private int zoom = 13;
    private double width = 800;
    private double height = 600;

    @Override public double toX(double lat, double lon) {
        return WebMercator.x(lon, zoom) - WebMercator.x(centerLon, zoom) + width / 2;
    }

    @Override public double toY(double lat, double lon) {
        return WebMercator.y(lat, zoom) - WebMercator.y(centerLat, zoom) + height / 2;
    }

    @Override public double toLat(double x, double y) {
        return WebMercator.lat(y - height / 2 + WebMercator.y(centerLat, zoom), zoom);
    }

    @Override public double toLon(double x, double y) {
        return WebMercator.lon(x - width / 2 + WebMercator.x(centerLon, zoom), zoom);
    }

    public void setSize(double width, double height) {
        this.width = width;
        this.height = height;
    }

    public void setCenter(double lat, double lon) {
        this.centerLat = Math.max(-WebMercator.MAX_LAT, Math.min(WebMercator.MAX_LAT, lat));
        this.centerLon = lon;
    }

    public void setZoom(int zoom) {
        this.zoom = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, zoom));
    }

    /** Moves the map with the mouse: the content follows the drag. */
    public void pan(double dxPixels, double dyPixels) {
        setCenter(toLat(width / 2 - dxPixels, height / 2 - dyPixels),
                toLon(width / 2 - dxPixels, height / 2 - dyPixels));
    }

    /** Changes the zoom and keeps the position under the mouse where it is. */
    public void zoomAt(double x, double y, int levels) {
        double lat = toLat(x, y);
        double lon = toLon(x, y);
        setZoom(zoom + levels);
        // Put the centre so that (lat, lon) is again at pixel (x, y).
        double worldX = WebMercator.x(lon, zoom) - (x - width / 2);
        double worldY = WebMercator.y(lat, zoom) - (y - height / 2);
        setCenter(WebMercator.lat(worldY, zoom), WebMercator.lon(worldX, zoom));
    }

    /** Centres on a rectangle and picks the largest zoom that shows all of it. */
    public void fit(double minLat, double minLon, double maxLat, double maxLon) {
        setCenter((minLat + maxLat) / 2, (minLon + maxLon) / 2);
        for (int z = MAX_ZOOM; z >= MIN_ZOOM; z--) {
            zoom = z;
            double w = WebMercator.x(maxLon, z) - WebMercator.x(minLon, z);
            double h = WebMercator.y(minLat, z) - WebMercator.y(maxLat, z);
            if (w <= width && h <= height) {
                return;
            }
        }
    }

    public double centerLat() { return centerLat; }

    public double centerLon() { return centerLon; }

    public int zoom() { return zoom; }

    public double width() { return width; }

    public double height() { return height; }
}
