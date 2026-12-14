package com.erp.ui.map;

import com.erp.core.Edge;
import com.erp.core.MapLayer;
import com.erp.core.RoadGraph;
import com.erp.core.Route;
import com.erp.core.Viewport;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

public final class RoadLayer implements MapLayer {

    private final RoadGraph graph;
    private final ProjectedNodes nodes;

    public RoadLayer(RoadGraph graph) {
        this.graph = graph;
        this.nodes = new ProjectedNodes(graph);
    }

    @Override
    public void draw(GraphicsContext gc, Viewport vp) {
        // 0.8 = the old 0.55 stroke drawn twice (each two-way street is two overlapping edges);
        // a single path paints the overlap once, so the opacity is raised to keep the same look.
        gc.setStroke(Color.rgb(70, 80, 110, 0.8));
        gc.setLineWidth(1.2);
        // One path for the whole network: a single stroke() is far cheaper than one strokeLine() per edge.
        gc.beginPath();
        for (int n = 0; n < graph.nodeCount(); n++) {
            for (Edge e : graph.outgoing(n)) {
                nodes.addEdge(gc, vp, e);
            }
        }
        gc.stroke();
    }

    public static void strokeEdge(GraphicsContext gc, Viewport vp, RoadGraph g, Edge e) {
        gc.beginPath();
        addEdge(gc, vp, g, e);
        gc.stroke();
    }

    /** Appends the edge to the current path, skipping edges that lie entirely off the canvas. */
    public static void addEdge(GraphicsContext gc, Viewport vp, RoadGraph g, Edge e) {
        double x1 = vp.toX(g.lat(e.from()), g.lon(e.from()));
        double y1 = vp.toY(g.lat(e.from()), g.lon(e.from()));
        double x2 = vp.toX(g.lat(e.to()), g.lon(e.to()));
        double y2 = vp.toY(g.lat(e.to()), g.lon(e.to()));
        double width = gc.getCanvas().getWidth();
        double height = gc.getCanvas().getHeight();
        if ((x1 < 0 && x2 < 0) || (y1 < 0 && y2 < 0) || (x1 > width && x2 > width) || (y1 > height && y2 > height)) {
            return;
        }
        gc.moveTo(x1, y1);
        gc.lineTo(x2, y2);
    }

    public static void strokeRoute(GraphicsContext gc, Viewport vp, RoadGraph g, Route route) {
        if (route == null) {
            return;
        }
        gc.beginPath();
        for (Edge e : route.edges()) {
            addEdge(gc, vp, g, e);
        }
        gc.stroke();
    }
}
