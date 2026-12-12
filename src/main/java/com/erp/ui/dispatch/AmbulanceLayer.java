package com.erp.ui.dispatch;

import com.erp.core.Ambulance;
import com.erp.core.MapLayer;
import com.erp.core.RoadGraph;
import com.erp.core.Viewport;
import com.erp.dispatch.AmbulanceFleet;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

public final class AmbulanceLayer implements MapLayer {
    static final Color FREE = Color.web("#2e7d32");
    static final Color BUSY = Color.web("#9e9e9e");
    private static final double SIZE = 10;

    private final RoadGraph graph;
    private final AmbulanceFleet fleet;

    public AmbulanceLayer(RoadGraph graph, AmbulanceFleet fleet) {
        this.graph = Objects.requireNonNull(graph);
        this.fleet = Objects.requireNonNull(fleet);
    }

    @Override
    public void draw(GraphicsContext gc, Viewport vp) {
        Map<Integer, Integer> perNode = new HashMap<>();
        for (Ambulance a : fleet.all()) {
            int index = perNode.merge(a.nodeId(), 1, Integer::sum) - 1;
            double x = vp.toX(graph.lat(a.nodeId()), graph.lon(a.nodeId())) + 12 + index * (SIZE + 2);
            double y = vp.toY(graph.lat(a.nodeId()), graph.lon(a.nodeId())) - 12;
            gc.setFill(fleet.isAvailable(a.id()) ? FREE : BUSY);
            gc.fillRoundRect(x - SIZE / 2, y - SIZE / 2, SIZE, SIZE, 3, 3);
            gc.setStroke(Color.WHITE);
            gc.setLineWidth(1);
            gc.strokeRoundRect(x - SIZE / 2, y - SIZE / 2, SIZE, SIZE, 3, 3);
        }
    }
}
