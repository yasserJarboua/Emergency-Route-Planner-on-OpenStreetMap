package com.erp.ui.dispatch;

import com.erp.api.NominatimClient;
import com.erp.ui.Background;
import com.erp.ui.Cards;
import javafx.beans.binding.Bindings;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.Objects;
import java.util.function.Consumer;

public final class AddressSearchBox extends VBox {
    private final NominatimClient nominatim;
    private final NominatimClient.Bounds bounds;
    private final Consumer<NominatimClient.Place> onPlaceChosen;
    private final TextField address = new TextField();
    private final Button search = new Button("Search");
    private final ListView<NominatimClient.Place> results = new ListView<>();
    private final Label message = new Label();

    public AddressSearchBox(NominatimClient nominatim, NominatimClient.Bounds bounds,
                            Consumer<NominatimClient.Place> onPlaceChosen) {
        super(8);
        this.nominatim = Objects.requireNonNull(nominatim);
        this.bounds = bounds;
        this.onPlaceChosen = Objects.requireNonNull(onPlaceChosen);

        address.setPromptText("Street, number or place");
        HBox.setHgrow(address, Priority.ALWAYS);
        Cards.primary(search);
        search.setMinWidth(80);
        results.setPrefHeight(120);
        results.visibleProperty().bind(Bindings.isNotEmpty(results.getItems()));
        results.managedProperty().bind(results.visibleProperty());
        results.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(NominatimClient.Place place, boolean empty) {
                super.updateItem(place, empty);
                setText(empty || place == null ? null : place.displayName());
            }
        });
        results.getSelectionModel().selectedItemProperty().addListener((obs, old, place) -> {
            if (place != null) {
                this.onPlaceChosen.accept(place);
            }
        });
        message.getStyleClass().add("caption");
        message.setWrapText(true);
        message.visibleProperty().bind(message.textProperty().isNotEmpty());
        message.managedProperty().bind(message.visibleProperty());

        search.setOnAction(e -> runSearch());
        address.setOnAction(e -> search.fire());
        getChildren().addAll(new HBox(8, address, search), results, message);
    }

    private void runSearch() {
        String text = address.getText();
        if (text == null || text.isBlank()) {
            message.setText("Type an address first.");
            return;
        }
        search.setDisable(true);
        results.getItems().clear();
        message.setText("Searching...");
        Background.run(() -> nominatim.search(text, 5, bounds), places -> {
            search.setDisable(false);
            results.getItems().setAll(places);
            message.setText(places.isEmpty() ? "No address found in this area." : "");
        }, error -> {
            search.setDisable(false);
            message.setText("Address search failed: " + error);
        });
    }
}
