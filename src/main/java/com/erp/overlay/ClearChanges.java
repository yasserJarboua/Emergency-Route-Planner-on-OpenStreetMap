package com.erp.overlay;

import com.erp.core.Scenario;

public final class ClearChanges implements OverlayChange {
    private final ScenarioOverlay overlay;
    private Scenario before;

    public ClearChanges(ScenarioOverlay overlay) {
        this.overlay = overlay;
    }

    @Override
    public void apply() {
        before = overlay.toScenario(0, "");
        overlay.clear();
    }

    @Override
    public void undo() {
        overlay.load(before);
    }

    @Override
    public String description() {
        return "Cleared every closure and slowdown.";
    }
}
