package com.erp.ui.map;

import com.erp.core.Viewport;
import com.erp.geo.WebMercator;

public final class MercatorViewport implements Viewport {

    public static final int MIN_ZOOM = 3;
    public static final int MAX_ZOOM = 19;

    private double centerLat = 33.5731;
    private double centerLon = -7.5898;
    private int zoom = 13;
    private double width = 800;
    private double height = 600;

    // Cached projection of the centre; recomputed only when zoom or centre change.
    private int cachedZoom = -1;
    private double cachedLat = Double.NaN;
    private double cachedLon = Double.NaN;
    private double worldSize;
    private double centerX;
    private double centerY;

    private void sync() {
        if (zoom != cachedZoom || centerLat != cachedLat || centerLon != cachedLon) {
            worldSize = WebMercator.worldSize(zoom);
            centerX = WebMercator.unitX(centerLon) * worldSize;
            centerY = WebMercator.unitY(centerLat) * worldSize;
            cachedZoom = zoom;
            cachedLat = centerLat;
            cachedLon = centerLon;
        }
    }

    @Override public double toX(double lat, double lon) {
        return pixelX(WebMercator.unitX(lon));
    }

    @Override public double toY(double lat, double lon) {
        return pixelY(WebMercator.unitY(lat));
    }

    /** Screen x of a point given by {@link WebMercator#unitX}: no trigonometry, for drawing many points. */
    public double pixelX(double unitX) {
        sync();
        return unitX * worldSize - centerX + width / 2;
    }

    /** Screen y of a point given by {@link WebMercator#unitY}: no trigonometry, for drawing many points. */
    public double pixelY(double unitY) {
        sync();
        return unitY * worldSize - centerY + height / 2;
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

    public void pan(double dxPixels, double dyPixels) {
        setCenter(toLat(width / 2 - dxPixels, height / 2 - dyPixels),
                toLon(width / 2 - dxPixels, height / 2 - dyPixels));
    }

    public void zoomAt(double x, double y, int levels) {
        double lat = toLat(x, y);
        double lon = toLon(x, y);
        setZoom(zoom + levels);
        double worldX = WebMercator.x(lon, zoom) - (x - width / 2);
        double worldY = WebMercator.y(lat, zoom) - (y - height / 2);
        setCenter(WebMercator.lat(worldY, zoom), WebMercator.lon(worldX, zoom));
    }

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
