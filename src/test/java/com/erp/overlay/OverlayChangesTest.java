package com.erp.overlay;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.erp.core.Edge;
import com.erp.core.RoadGraph;
import com.erp.core.Scenario;
import com.erp.testsupport.TestGraphs;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class OverlayChangesTest {
    private final RoadGraph grid = TestGraphs.smallGrid();
    private final ScenarioOverlay overlay = new ScenarioOverlay();

    @Test
    void undoingAClosureReopensBothDirections() {
        ToggleStreet close = new ToggleStreet(overlay, grid, edge(1, 2));
        close.apply();
        assertTrue(overlay.isClosed(edge(2, 1)));
        assertEquals("Closed Avenue 1-2.", close.description());

        close.undo();

        assertTrue(overlay.isEmpty());
        assertEquals("Closed Avenue 1-2.", close.description());
    }

    @Test
    void undoingAReopeningClosesTheStreetAgain() {
        overlay.closeStreet(grid, edge(1, 2));
        ToggleStreet reopen = new ToggleStreet(overlay, grid, edge(1, 2));
        reopen.apply();
        assertTrue(overlay.isEmpty());
        assertEquals("Reopened Avenue 1-2.", reopen.description());

        reopen.undo();

        assertTrue(overlay.isClosed(edge(1, 2)));
        assertTrue(overlay.isClosed(edge(2, 1)));
    }

    @Test
    void undoRestoresADirectionThatWasClosedAlone() {
        overlay.close(edge(1, 2).id());
        ToggleStreet reopen = new ToggleStreet(overlay, grid, edge(1, 2));
        reopen.apply();

        reopen.undo();

        assertTrue(overlay.isClosed(edge(1, 2)));
        assertFalse(overlay.isClosed(edge(2, 1)));
    }

    @Test
    void undoingASlowdownGivesBackTheEarlierSpeedsNotFullSpeed() {
        overlay.slowDown(edge(0, 1).id(), 0.5);
        SlowDown rushHour = new SlowDown(overlay, List.of(edge(0, 1), edge(1, 2)), 0.4);
        rushHour.apply();
        assertEquals(0.4, overlay.speedFactor(edge(0, 1)), 1e-9);
        assertEquals("2 road segments slowed down.", rushHour.description());

        rushHour.undo();

        assertEquals(0.5, overlay.speedFactor(edge(0, 1)), 1e-9);
        assertEquals(1.0, overlay.speedFactor(edge(1, 2)), 1e-9);
        assertEquals(1, overlay.toScenario(1, "x").speedFactors().size());
    }

    @Test
    void undoingALoadBringsBackTheChangesMadeBefore() {
        overlay.closeStreet(grid, edge(4, 5));
        Scenario saved = new Scenario(1, 1, "Works", Set.of(edge(1, 2).id()), Map.of(edge(0, 3).id(), 0.5));
        LoadScenario load = new LoadScenario(overlay, saved);
        load.apply();
        assertFalse(overlay.isClosed(edge(4, 5)));
        assertTrue(overlay.isClosed(edge(1, 2)));

        load.undo();

        assertTrue(overlay.isClosed(edge(4, 5)));
        assertTrue(overlay.isClosed(edge(5, 4)));
        assertFalse(overlay.isClosed(edge(1, 2)));
        assertEquals(1.0, overlay.speedFactor(edge(0, 3)), 1e-9);
    }

    @Test
    void undoingAClearBringsEveryClosureAndSlowdownBack() {
        overlay.closeStreet(grid, edge(4, 5));
        overlay.slowDown(edge(0, 3).id(), 0.4);
        ClearChanges clear = new ClearChanges(overlay);
        clear.apply();
        assertTrue(overlay.isEmpty());

        clear.undo();

        assertTrue(overlay.isClosed(edge(5, 4)));
        assertEquals(0.4, overlay.speedFactor(edge(0, 3)), 1e-9);
    }

    private Edge edge(int from, int to) {
        return grid.outgoing(from).stream().filter(e -> e.to() == to).findFirst().orElseThrow();
    }
}
