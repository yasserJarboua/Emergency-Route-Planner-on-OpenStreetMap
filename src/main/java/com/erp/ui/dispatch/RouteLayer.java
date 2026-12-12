package com.erp.ui.dispatch;

import com.erp.core.Edge;
import com.erp.core.MapLayer;
import com.erp.core.RoadGraph;
import com.erp.core.Route;
import com.erp.core.Viewport;
import com.erp.dispatch.DispatchDecision;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;

import java.util.Objects;

public final class RouteLayer implements MapLayer {
    static final Color TO_PATIENT = Color.web("#ef6c00");
    static final Color TO_HOSPITAL = Color.web("#6a1b9a");
    static final Color INCIDENT = Color.web("#d50000");

    private final RoadGraph graph;
    private double incidentLat = Double.NaN;
    private double incidentLon = Double.NaN;
    private Route toPatient;
    private Route toHospital;

    public RouteLayer(RoadGraph graph) {
        this.graph = Objects.requireNonNull(graph);
    }

    public void showIncident(double lat, double lon) {
        incidentLat = lat;
        incidentLon = lon;
        toPatient = null;
        toHospital = null;
    }

    public void show(DispatchDecision decision) {
        showIncident(decision.incident().lat(), decision.incident().lon());
        toPatient = decision.toPatient();
        toHospital = decision.toHospital();
    }

    public void clear() {
        showIncident(Double.NaN, Double.NaN);
    }

    @Override
    public void draw(GraphicsContext gc, Viewport vp) {
        gc.setLineCap(StrokeLineCap.ROUND);
        gc.setLineJoin(StrokeLineJoin.ROUND);
        if (toHospital != null) {
            gc.setLineDashes(8, 6);
            drawRoute(gc, vp, toHospital, TO_HOSPITAL, 4);
            gc.setLineDashes((double[]) null);
        }
        if (toPatient != null) {
            drawRoute(gc, vp, toPatient, TO_PATIENT, 5);
        }
        if (!Double.isNaN(incidentLat)) {
            double x = vp.toX(incidentLat, incidentLon);
            double y = vp.toY(incidentLat, incidentLon);
            gc.setStroke(INCIDENT);
            gc.setLineWidth(4);
            gc.strokeLine(x - 7, y - 7, x + 7, y + 7);
            gc.strokeLine(x - 7, y + 7, x + 7, y - 7);
        }
    }

    private void drawRoute(GraphicsContext gc, Viewport vp, Route route, Color color, double width) {
        gc.setStroke(color);
        gc.setLineWidth(width);
        for (Edge e : route.edges()) {
            gc.strokeLine(vp.toX(graph.lat(e.from()), graph.lon(e.from())),
                    vp.toY(graph.lat(e.from()), graph.lon(e.from())),
                    vp.toX(graph.lat(e.to()), graph.lon(e.to())),
                    vp.toY(graph.lat(e.to()), graph.lon(e.to())));
        }
    }
}
