package com.erp.ui.dispatch;

import com.erp.dispatch.DirectionsBuilder;
import com.erp.ui.Cards;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;

public final class DirectionsList extends VBox {
    private final ListView<String> steps = new ListView<>();

    public DirectionsList() {
        super(8);
        getChildren().addAll(Cards.title("Directions"), steps);
        VBox.setVgrow(steps, Priority.ALWAYS);
        steps.setPlaceholder(Cards.placeholder("Turn-by-turn directions appear here after a dispatch."));
        steps.setCellFactory(list -> new ListCell<>() {
            {
                setWrapText(true);
                setPrefWidth(0);
            }

            @Override
            protected void updateItem(String line, boolean empty) {
                super.updateItem(line, empty);
                setText(empty ? null : line);
                getStyleClass().remove("directions-heading");
                if (!empty && line != null && line.startsWith("TO THE ")) {
                    getStyleClass().add("directions-heading");
                }
            }
        });
    }

    public void show(List<DirectionsBuilder.Instruction> toPatient, List<DirectionsBuilder.Instruction> toHospital) {
        steps.getItems().setAll(lines(toPatient, toHospital));
    }

    public void clear() {
        steps.getItems().clear();
    }

    static List<String> lines(List<DirectionsBuilder.Instruction> toPatient,
                              List<DirectionsBuilder.Instruction> toHospital) {
        List<String> lines = new ArrayList<>();
        lines.add("TO THE PATIENT");
        int step = 1;
        for (DirectionsBuilder.Instruction i : toPatient) {
            lines.add(step++ + ". " + i.text());
        }
        if (toHospital != null && !toHospital.isEmpty()) {
            lines.add("TO THE HOSPITAL");
            step = 1;
            for (DirectionsBuilder.Instruction i : toHospital) {
                lines.add(step++ + ". " + i.text());
            }
        }
        return lines;
    }
}
