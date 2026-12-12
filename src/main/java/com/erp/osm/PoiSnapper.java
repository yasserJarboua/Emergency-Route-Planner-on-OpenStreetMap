package com.erp.osm;

import com.erp.core.Hospital;
import com.erp.core.RoadGraph;
import com.erp.core.Station;
import java.util.ArrayList;
import java.util.List;

/**
 * Attaches hospitals and stations to the road network: each one gets the graph
 * node closest to it, which is where routes start or end.
 */
public final class PoiSnapper {

    private PoiSnapper() {}

    public static List<Station> snapStations(List<Station> stations, RoadGraph g) {
        List<Station> result = new ArrayList<>();
        for (Station s : stations) {
            result.add(new Station(s.id(), s.name(), s.lat(), s.lon(), g.nearestNode(s.lat(), s.lon())));
        }
        return result;
    }

    public static List<Hospital> snapHospitals(List<Hospital> hospitals, RoadGraph g) {
        List<Hospital> result = new ArrayList<>();
        for (Hospital h : hospitals) {
            result.add(new Hospital(h.id(), h.name(), h.lat(), h.lon(), g.nearestNode(h.lat(), h.lon())));
        }
        return result;
    }
}
