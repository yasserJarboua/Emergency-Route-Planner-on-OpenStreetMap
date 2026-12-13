package com.erp.ui;

import javafx.application.Platform;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

public final class AppHeader extends HBox {
    private final Label areaChip = new Label("No area loaded");

    public AppHeader() {
        StackPane logo = new StackPane(logoBar(20, 6), logoBar(6, 20));
        logo.getStyleClass().add("app-logo");
        Label title = new Label("Emergency Route Planner");
        title.getStyleClass().add("app-title");
        Label subtitle = new Label("Ambulance dispatch on OpenStreetMap");
        subtitle.getStyleClass().add("app-subtitle");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        areaChip.getStyleClass().add("chip");
        Button close = new Button("Close");
        close.getStyleClass().add("header-button");
        close.setTooltip(new Tooltip("Close the application (Ctrl+Q)"));
        close.setOnAction(e -> Platform.exit());
        getChildren().addAll(logo, new VBox(title, subtitle), spacer, areaChip, close);
        getStyleClass().add("app-header");
    }

    public void showArea(String name, int stations, int hospitals, int ambulances) {
        areaChip.setText(name + "   |   " + stations + " stations   |   "
                + hospitals + " hospitals   |   " + ambulances + " ambulances");
    }

    private static Region logoBar(double width, double height) {
        Region bar = new Region();
        bar.getStyleClass().add("app-logo-bar");
        bar.setMinSize(width, height);
        bar.setMaxSize(width, height);
        return bar;
    }
}
