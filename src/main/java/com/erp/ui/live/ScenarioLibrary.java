package com.erp.ui.live;

import com.erp.core.Scenario;
import com.erp.core.ScenarioDao;
import com.erp.overlay.ScenarioOverlay;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

public final class ScenarioLibrary {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneOffset.UTC);

    private final ScenarioDao dao;
    private final ScenarioOverlay overlay;
    private final long areaId;
    private final Supplier<Instant> now;

    public ScenarioLibrary(ScenarioDao dao, ScenarioOverlay overlay, long areaId, Supplier<Instant> now) {
        this.dao = dao;
        this.overlay = overlay;
        this.areaId = areaId;
        this.now = now;
    }

    public List<Scenario> saved() {
        return dao.findByArea(areaId);
    }

    public Optional<String> saveCurrent() {
        if (overlay.isEmpty()) {
            return Optional.empty();
        }
        String name = "Scenario " + TIME.format(now.get());
        dao.save(overlay.toScenario(areaId, name));
        return Optional.of(name);
    }
}
