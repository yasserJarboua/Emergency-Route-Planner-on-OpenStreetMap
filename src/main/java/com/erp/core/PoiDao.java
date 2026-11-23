package com.erp.core;

import java.util.List;

public interface PoiDao {
    /** Replaces the stations and hospitals for one downloaded area. */
    void saveForArea(long areaId, List<Station> stations, List<Hospital> hospitals);

    List<Station> findStations(long areaId);

    List<Hospital> findHospitals(long areaId);
}
