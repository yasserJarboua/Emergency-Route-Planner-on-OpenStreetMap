package com.erp.ui;

import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

public final class Cards {

    private Cards() {}

    public static VBox card(String title, Node... content) {
        VBox card = new VBox();
        card.getStyleClass().add("card");
        if (title != null) {
            card.getChildren().add(title(title));
        }
        card.getChildren().addAll(content);
        return card;
    }

    public static Label title(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("card-title");
        return label;
    }

    public static Label caption(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("caption");
        label.setWrapText(true);
        label.setMinHeight(Region.USE_PREF_SIZE);
        return label;
    }

    public static Label placeholder(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("placeholder");
        label.setWrapText(true);
        label.setMinHeight(Region.USE_PREF_SIZE);
        return label;
    }

    public static Label status(Label label) {
        label.getStyleClass().add("status-text");
        label.setWrapText(true);
        label.setMinHeight(Region.USE_PREF_SIZE);
        label.visibleProperty().bind(label.textProperty().isNotEmpty());
        label.managedProperty().bind(label.visibleProperty());
        return label;
    }

    public static Button primary(Button button) {
        button.getStyleClass().add("primary");
        return button;
    }

    public static ScrollPane sidebar(VBox content, double width, boolean fillHeight) {
        ScrollPane side = new ScrollPane(content);
        side.getStyleClass().add("sidebar");
        side.setFitToWidth(true);
        side.setFitToHeight(fillHeight);
        side.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        side.setPrefWidth(width);
        side.setMinWidth(width);
        return side;
    }
}
