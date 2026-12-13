package com.erp.ui.visualiser;

import com.erp.core.MapLayer;
import com.erp.core.RoadGraph;
import com.erp.core.Viewport;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

public final class LandmarkLayer implements MapLayer {
    static final Color LANDMARK = Color.web("#8e24aa");
    private static final double SIZE = 7;

    private final RoadGraph graph;
    private int[] landmarks = new int[0];

    public LandmarkLayer(RoadGraph graph) {
        this.graph = graph;
    }

    public void show(int[] landmarks) {
        this.landmarks = landmarks.clone();
    }

    public void clear() {
        landmarks = new int[0];
    }

    @Override
    public void draw(GraphicsContext gc, Viewport vp) {
        for (int node : landmarks) {
            double x = vp.toX(graph.lat(node), graph.lon(node));
            double y = vp.toY(graph.lat(node), graph.lon(node));
            double[] xs = {x, x + SIZE, x, x - SIZE};
            double[] ys = {y - SIZE, y, y + SIZE, y};
            gc.setFill(LANDMARK);
            gc.fillPolygon(xs, ys, 4);
            gc.setStroke(Color.WHITE);
            gc.setLineWidth(1.5);
            gc.strokePolygon(xs, ys, 4);
        }
    }
}
