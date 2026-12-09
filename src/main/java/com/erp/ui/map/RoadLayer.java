package com.erp.ui.map;

import com.erp.core.Edge;
import com.erp.core.MapLayer;
import com.erp.core.RoadGraph;
import com.erp.core.Route;
import com.erp.core.Viewport;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

/** Draws every road of the graph as a thin line, so the user sees what was downloaded. */
public final class RoadLayer implements MapLayer {

    private final RoadGraph graph;

    public RoadLayer(RoadGraph graph) {
        this.graph = graph;
    }

    @Override
    public void draw(GraphicsContext gc, Viewport vp) {
        gc.setStroke(Color.rgb(70, 80, 110, 0.55));
        gc.setLineWidth(1.2);
        for (int n = 0; n < graph.nodeCount(); n++) {
            for (Edge e : graph.outgoing(n)) {
                strokeEdge(gc, vp, graph, e);
            }
        }
    }

    /** Draws one edge with the current colour and width, unless it is completely off the screen. */
    public static void strokeEdge(GraphicsContext gc, Viewport vp, RoadGraph g, Edge e) {
        double x1 = vp.toX(g.lat(e.from()), g.lon(e.from()));
        double y1 = vp.toY(g.lat(e.from()), g.lon(e.from()));
        double x2 = vp.toX(g.lat(e.to()), g.lon(e.to()));
        double y2 = vp.toY(g.lat(e.to()), g.lon(e.to()));
        double width = gc.getCanvas().getWidth();
        double height = gc.getCanvas().getHeight();
        if ((x1 < 0 && x2 < 0) || (y1 < 0 && y2 < 0) || (x1 > width && x2 > width) || (y1 > height && y2 > height)) {
            return;
        }
        gc.strokeLine(x1, y1, x2, y2);
    }

    /** Draws all the edges of a route with the current colour and width. */
    public static void strokeRoute(GraphicsContext gc, Viewport vp, RoadGraph g, Route route) {
        if (route == null) {
            return;
        }
        for (Edge e : route.edges()) {
            strokeEdge(gc, vp, g, e);
        }
    }
}
