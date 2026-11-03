package com.erp.core;

// Viewport.java (lat/lon <-> pixels)
public interface Viewport {
    double toX(double lat, double lon);

    double toY(double lat, double lon);

    double toLat(double x, double y);

    double toLon(double x, double y);
}
