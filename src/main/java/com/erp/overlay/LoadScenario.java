package com.erp.overlay;

import com.erp.core.Scenario;

public final class LoadScenario implements OverlayChange {
    private final ScenarioOverlay overlay;
    private final Scenario scenario;
    private Scenario before;

    public LoadScenario(ScenarioOverlay overlay, Scenario scenario) {
        this.overlay = overlay;
        this.scenario = scenario;
    }

    @Override
    public void apply() {
        before = overlay.toScenario(scenario.areaId(), "");
        overlay.load(scenario);
    }

    @Override
    public void undo() {
        overlay.load(before);
    }

    @Override
    public String description() {
        return "Loaded " + scenario.name() + ": " + scenario.closedEdgeIds().size() + " closed and "
                + scenario.speedFactors().size() + " slowed road segments.";
    }
}
