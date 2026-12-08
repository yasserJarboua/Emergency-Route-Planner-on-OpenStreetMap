package com.erp.core;

import com.erp.overlay.Scenario;
import java.util.List;

/** Stores closures and slowdowns (scenario tables). Never touches nodes or edges. */
public interface ScenarioDao {

    /** @return the id given to the scenario */
    long save(Scenario scenario);

    List<Scenario> findByArea(long areaId);

    void delete(long scenarioId);
}
