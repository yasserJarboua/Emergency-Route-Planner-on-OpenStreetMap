package com.erp.ui.dispatch;

import com.erp.dispatch.DirectionsBuilder;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;

public final class DirectionsList extends VBox {
    private final ListView<String> steps = new ListView<>();

    public DirectionsList() {
        super(4);
        getChildren().addAll(new Label("Directions"), steps);
        VBox.setVgrow(steps, Priority.ALWAYS);
        steps.setPlaceholder(new Label("Click the map to report an incident"));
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
