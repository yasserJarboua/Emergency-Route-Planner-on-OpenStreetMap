package com.erp.overlay;

public interface OverlayChange {
    void apply();

    void undo();

    String description();
}
