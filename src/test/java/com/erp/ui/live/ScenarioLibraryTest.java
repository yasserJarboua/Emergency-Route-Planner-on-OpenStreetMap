package com.erp.ui.live;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.erp.core.Scenario;
import com.erp.overlay.ScenarioOverlay;
import com.erp.testsupport.InMemoryDaos;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ScenarioLibraryTest {
    private static final long AREA = 7;
    private static final Instant NOW = Instant.parse("2026-01-01T08:15:30Z");

    private final InMemoryDaos.Scenarios dao = new InMemoryDaos.Scenarios();
    private final ScenarioOverlay overlay = new ScenarioOverlay();
    private final ScenarioLibrary library = new ScenarioLibrary(dao, overlay, AREA, () -> NOW);

    @Test
    void nothingIsSavedWhenNoStreetIsClosedOrSlowedDown() {
        assertAll(
                () -> assertTrue(library.saveCurrent().isEmpty()),
                () -> assertTrue(library.saved().isEmpty()));
    }

    @Test
    void theCurrentChangesAreSavedUnderTheSimulatedTime() {
        overlay.close(3);
        overlay.slowDown(4, 0.5);

        String name = library.saveCurrent().orElseThrow();

        List<Scenario> saved = library.saved();
        assertAll(
                () -> assertEquals("Scenario 08:15:30", name),
                () -> assertEquals(1, saved.size()),
                () -> assertEquals(Set.of(3), saved.get(0).closedEdgeIds()),
                () -> assertEquals(Map.of(4, 0.5), saved.get(0).speedFactors()));
    }

    @Test
    void onlyTheScenariosOfThisAreaAreListed() {
        dao.save(new Scenario(0, AREA + 1, "Other area", Set.of(1), Map.of()));
        overlay.close(3);

        library.saveCurrent();

        assertEquals(List.of("Scenario 08:15:30"), library.saved().stream().map(Scenario::name).toList());
    }
}
