package com.erp.core;

import java.util.List;

public interface PoiDao {
    /** Replaces the stations and hospitals for one downloaded area. */
    void saveForArea(long areaId, List<Station> stations, List<Hospital> hospitals);

    List<Station> findStations(long areaId);

    List<Hospital> findHospitals(long areaId);

    /** Optional district metadata; implementations that store it override these methods. */
    default void savePlaces(long areaId, List<Place> places) {
        if (!places.isEmpty()) {
            throw new UnsupportedOperationException("This POI store does not support district names.");
        }
    }

    default List<Place> places(long areaId) {
        return List.of();
    }
}
