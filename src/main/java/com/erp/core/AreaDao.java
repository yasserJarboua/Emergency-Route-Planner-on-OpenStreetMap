package com.erp.core;

import java.util.List;
import java.util.Optional;

/** Stores downloaded areas and their road graph (tables: areas, nodes, edges). */
public interface AreaDao {

    /**
     * Saves the area and every node and edge of its graph (batch inserts).
     *
     * @return the id given to the area
     */
    long save(Area area, RoadGraph graph);

    /** Every saved area, most recent download first. */
    List<Area> findAll();

    /** The graph of an area, rebuilt from the database with the same node and edge ids. */
    Optional<RoadGraph> loadGraph(long areaId);

    /** Deletes the area and everything attached to it (graph, stations, incidents, scenarios). */
    void delete(long areaId);
}
