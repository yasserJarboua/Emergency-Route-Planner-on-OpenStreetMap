package com.erp.ui.map;

import com.erp.core.Edge;
import com.erp.core.RoadGraph;
import com.erp.core.Viewport;
import com.erp.geo.WebMercator;
import javafx.scene.canvas.GraphicsContext;

/**
 * The graph's nodes projected once to zoom-independent Web Mercator coordinates, so that drawing
 * thousands of edges each frame is a multiply-add per point instead of a sin and a log.
 */
public final class ProjectedNodes {
    private final RoadGraph graph;
    private final double[] unitX;
    private final double[] unitY;

    public ProjectedNodes(RoadGraph graph) {
        this.graph = graph;
        int n = graph.nodeCount();
        this.unitX = new double[n];
        this.unitY = new double[n];
        for (int i = 0; i < n; i++) {
            unitX[i] = WebMercator.unitX(graph.lon(i));
            unitY[i] = WebMercator.unitY(graph.lat(i));
        }
    }

    public double x(Viewport vp, int node) {
        return vp instanceof MercatorViewport m ? m.pixelX(unitX[node]) : vp.toX(graph.lat(node), graph.lon(node));
    }

    public double y(Viewport vp, int node) {
        return vp instanceof MercatorViewport m ? m.pixelY(unitY[node]) : vp.toY(graph.lat(node), graph.lon(node));
    }

    /** Appends the edge to the current path, skipping edges that lie entirely off the canvas. */
    public void addEdge(GraphicsContext gc, Viewport vp, Edge e) {
        double x1 = x(vp, e.from());
        double y1 = y(vp, e.from());
        double x2 = x(vp, e.to());
        double y2 = y(vp, e.to());
        double width = gc.getCanvas().getWidth();
        double height = gc.getCanvas().getHeight();
        if ((x1 < 0 && x2 < 0) || (y1 < 0 && y2 < 0) || (x1 > width && x2 > width) || (y1 > height && y2 > height)) {
            return;
        }
        gc.moveTo(x1, y1);
        gc.lineTo(x2, y2);
    }
}
