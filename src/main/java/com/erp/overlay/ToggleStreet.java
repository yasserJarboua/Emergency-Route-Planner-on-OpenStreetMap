package com.erp.overlay;

import com.erp.core.Edge;
import com.erp.core.RoadGraph;
import java.util.LinkedHashMap;
import java.util.Map;

public final class ToggleStreet implements OverlayChange {
    private final ScenarioOverlay overlay;
    private final RoadGraph graph;
    private final Edge edge;
    private final Map<Integer, Boolean> closedBefore = new LinkedHashMap<>();
    private boolean closing;

    public ToggleStreet(ScenarioOverlay overlay, RoadGraph graph, Edge edge) {
        this.overlay = overlay;
        this.graph = graph;
        this.edge = edge;
    }

    @Override
    public void apply() {
        closedBefore.clear();
        closedBefore.put(edge.id(), overlay.isClosed(edge));
        Edge back = ScenarioOverlay.reverseOf(graph, edge);
        if (back != null) {
            closedBefore.put(back.id(), overlay.isClosed(back));
        }
        closing = !overlay.isClosed(edge);
        if (closing) {
            overlay.closeStreet(graph, edge);
        } else {
            overlay.openStreet(graph, edge);
        }
    }

    @Override
    public void undo() {
        closedBefore.forEach((id, closed) -> {
            if (closed) {
                overlay.close(id);
            } else {
                overlay.open(id);
            }
        });
    }

    @Override
    public String description() {
        return (closing ? "Closed " : "Reopened ") + streetName() + ".";
    }

    private String streetName() {
        String name = edge.streetName();
        return name == null || name.isBlank() ? "an unnamed road" : name;
    }
}
