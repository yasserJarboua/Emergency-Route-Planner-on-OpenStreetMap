package com.erp.overlay;

import com.erp.core.Edge;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class SlowDown implements OverlayChange {
    private final ScenarioOverlay overlay;
    private final List<Edge> edges;
    private final double factor;
    private final Map<Integer, Double> factorBefore = new LinkedHashMap<>();

    public SlowDown(ScenarioOverlay overlay, List<Edge> edges, double factor) {
        this.overlay = overlay;
        this.edges = List.copyOf(edges);
        this.factor = factor;
    }

    @Override
    public void apply() {
        factorBefore.clear();
        for (Edge e : edges) {
            factorBefore.putIfAbsent(e.id(), overlay.speedFactor(e));
        }
        for (Edge e : edges) {
            overlay.slowDown(e.id(), factor);
        }
    }

    @Override
    public void undo() {
        factorBefore.forEach(overlay::slowDown);
    }

    @Override
    public String description() {
        return edges.size() + " road segments slowed down.";
    }
}
