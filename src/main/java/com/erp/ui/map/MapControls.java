package com.erp.ui.map;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

public final class MapControls extends VBox {
    private final MapView map;

    public MapControls(MapView map, Runnable fitArea) {
        this.map = map;
        Button zoomIn = new Button("+");
        zoomIn.setTooltip(new Tooltip("Zoom in"));
        zoomIn.setOnAction(e -> zoom(1));
        Button zoomOut = new Button("−");
        zoomOut.setTooltip(new Tooltip("Zoom out"));
        zoomOut.setOnAction(e -> zoom(-1));
        Button fit = new Button("Fit");
        fit.getStyleClass().add("fit");
        fit.setTooltip(new Tooltip("Show the whole area"));
        fit.setOnAction(e -> fitArea.run());
        getChildren().addAll(zoomIn, zoomOut, fit);
        getStyleClass().add("map-controls");
        setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        setPickOnBounds(false);
        StackPane.setAlignment(this, Pos.TOP_LEFT);
        StackPane.setMargin(this, new Insets(12));
    }

    private void zoom(int levels) {
        map.viewport().zoomAt(map.getWidth() / 2, map.getHeight() / 2, levels);
        map.redraw();
    }
}
