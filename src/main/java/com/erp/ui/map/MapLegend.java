package com.erp.ui.map;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

public final class MapLegend extends VBox {

    public MapLegend() {
        Label title = new Label("Legend");
        title.getStyleClass().add("legend-title");
        getChildren().addAll(title,
                row(marker("S", "#1e5ac8", "white"), "Ambulance station"),
                row(marker("H", "white", "#c81e1e"), "Hospital"),
                row(swatch("legend-marker", "-fx-background-color: #2e7d32; -fx-border-color: white;"),
                        "Free ambulance"),
                row(swatch("legend-marker", "-fx-background-color: #9e9e9e; -fx-border-color: white;"),
                        "Busy ambulance"),
                row(marker("X", "transparent", "#d50000"), "Incident"),
                row(line("#ef6c00", false), "Route to the patient"),
                row(line("#6a1b9a", true), "Route to the hospital"),
                row(line("#3c3c3c", true), "Route before a closure"),
                row(line("#145adc", false), "Route after a closure"),
                row(swatch("legend-dot", "-fx-background-color: #ffd600; -fx-border-color: black;"),
                        "Suggested station"));
        getStyleClass().add("legend");
        setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        setMouseTransparent(true);
        StackPane.setAlignment(this, Pos.BOTTOM_LEFT);
        StackPane.setMargin(this, new Insets(12));
    }

    private static HBox row(Node symbol, String text) {
        StackPane slot = new StackPane(symbol);
        slot.setMinWidth(20);
        HBox row = new HBox(8, slot, new Label(text));
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    private static Label marker(String letter, String background, String colour) {
        Label marker = new Label(letter);
        marker.getStyleClass().add("legend-marker");
        marker.setStyle("-fx-background-color: " + background + "; -fx-text-fill: " + colour + ";"
                + ("transparent".equals(background) ? " -fx-border-color: transparent; -fx-font-size: 12px;" : ""));
        return marker;
    }

    private static Region swatch(String shape, String style) {
        Region swatch = new Region();
        swatch.getStyleClass().add(shape);
        swatch.setStyle(style);
        return swatch;
    }

    private static Region line(String colour, boolean dashed) {
        return swatch("legend-line", dashed
                ? "-fx-background-color: transparent; -fx-border-color: " + colour
                        + "; -fx-border-style: dashed; -fx-border-width: 3 0 0 0;"
                : "-fx-background-color: " + colour + ";");
    }
}
