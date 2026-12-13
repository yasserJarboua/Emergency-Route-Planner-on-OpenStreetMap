package com.erp.ui.live;

import com.erp.core.Scenario;
import com.erp.ui.Cards;
import com.erp.ui.dispatch.DispatchPanel;
import java.util.List;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

public final class AreaToolsView extends VBox {
    private final RadioButton report = mode("Report an incident", "mode-report");
    private final RadioButton close = mode("Close or reopen a street", "mode-close");
    private final RadioButton rush = mode("Rush hour (500 m around, 40 % speed)", "mode-rush");
    private final Label status = Cards.status(new Label());
    private final Button undo = new Button("Undo the last change");
    private final ComboBox<Scenario> savedScenarios = new ComboBox<>();
    private final LiveChanges live;
    private final CoverageTool coverage;
    private final ScenarioLibrary scenarios;
    private final DispatchPanel dispatch;
    private final Runnable redraw;

    public AreaToolsView(LiveChanges live, CoverageTool coverage, ScenarioLibrary scenarios,
                         DispatchPanel dispatch, Runnable redraw) {
        super(12);
        this.live = live;
        this.coverage = coverage;
        this.scenarios = scenarios;
        this.dispatch = dispatch;
        this.redraw = redraw;
        status.setId("tool-status");
        undo.setId("undo-change");
        undo.setDisable(true);
        undo.setOnAction(e -> live.undo().ifPresent(this::show));
        getChildren().setAll(clickCard(), coverageCard(), scenarioCard());
    }

    public void mapClicked(double lat, double lon) {
        if (report.isSelected()) {
            live.dispatch(() -> dispatch.dispatchAt(lat, lon));
            status.setText("");
        } else if (close.isSelected()) {
            live.toggleStreet(lat, lon).ifPresent(this::show);
        } else {
            show(live.rushHour(lat, lon));
        }
    }

    private VBox clickCard() {
        ToggleGroup group = new ToggleGroup();
        for (RadioButton button : List.of(report, close, rush)) {
            button.setToggleGroup(group);
        }
        report.setSelected(true);
        return Cards.card("Map click", Cards.caption("Choose what happens when you click the map."),
                report, close, rush, undo, status);
    }

    private VBox coverageCard() {
        Button show = new Button("Show 8-minute coverage");
        show.setOnAction(e -> show(coverage.show()));
        Button suggest = new Button("Where should the next station go?");
        suggest.setOnAction(e -> show(coverage.suggestStation()));
        return Cards.card("Coverage and stations",
                Cards.caption("Roads reached within 8 minutes, one colour per station."), show, suggest);
    }

    private VBox scenarioCard() {
        savedScenarios.setPromptText("Load a saved scenario");
        savedScenarios.setConverter(new StringConverter<>() {
            @Override
            public String toString(Scenario scenario) {
                return scenario == null ? "" : scenario.name();
            }

            @Override
            public Scenario fromString(String text) {
                return null;
            }
        });
        savedScenarios.getItems().setAll(scenarios.saved());
        savedScenarios.setOnAction(e -> {
            Scenario chosen = savedScenarios.getValue();
            if (chosen != null) {
                show(live.load(chosen));
            }
        });
        savedScenarios.setMaxWidth(Double.MAX_VALUE);

        Button save = new Button("Save closures and slowdowns as a scenario");
        save.setOnAction(e -> saveScenario());
        Button clear = new Button("Clear closures and slowdowns");
        clear.getStyleClass().add("danger");
        clear.setOnAction(e -> show(live.clear()));
        return Cards.card("Scenarios", Cards.caption("Save the current closures and slowdowns, or load saved ones."),
                save, savedScenarios, clear);
    }

    private void saveScenario() {
        scenarios.saveCurrent().ifPresentOrElse(name -> {
            savedScenarios.getItems().setAll(scenarios.saved());
            status.setText("Saved " + name + ".");
        }, () -> status.setText("Nothing to save: no street is closed or slowed down."));
    }

    private void show(String message) {
        status.setText(message);
        undo.setDisable(!live.canUndo());
        redraw.run();
    }

    private static RadioButton mode(String text, String id) {
        RadioButton button = new RadioButton(text);
        button.setId(id);
        button.getStyleClass().add("mode-option");
        button.setMaxWidth(Double.MAX_VALUE);
        return button;
    }
}
