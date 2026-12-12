package com.erp.osm;

import com.erp.core.Hospital;
import com.erp.core.Place;
import com.erp.core.Station;
import com.erp.geo.Haversine;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Finds the hospitals (amenity=hospital), the ambulance stations
 * (emergency=ambulance_station) and the district names in an OSM file.
 *
 * In OSM a hospital is either a single tagged point or the outline of its
 * building (a way). For an outline we use the middle of its points.
 * The results have node = -1; PoiSnapper attaches them to the graph.
 */
public final class PoiExtractor {

    private PoiExtractor() {}

    public static List<Hospital> hospitals(OsmData data) {
        List<Hospital> result = new ArrayList<>();
        for (Found f : find(data, "amenity", "hospital")) {
            result.add(new Hospital(f.id, f.name, f.lat, f.lon, -1));
        }
        return result;
    }

    public static List<Station> stations(OsmData data) {
        List<Station> result = new ArrayList<>();
        for (Found f : find(data, "emergency", "ambulance_station")) {
            result.add(new Station(f.id, f.name, f.lat, f.lon, -1));
        }
        return result;
    }

    public static List<Place> places(OsmData data) {
        List<Place> result = new ArrayList<>();
        for (OsmData.Point p : data.points()) {
            String place = p.tags().get("place");
            String name = p.tags().get("name");
            if (name != null && place != null
                    && (place.equals("suburb") || place.equals("neighbourhood") || place.equals("quarter"))) {
                result.add(new Place(name, p.lat(), p.lon()));
            }
        }
        return result;
    }

    /** The name of the closest place, or the fallback when the list is empty. */
    public static String districtOf(List<Place> places, double lat, double lon, String fallback) {
        String best = fallback;
        double bestMeters = Double.POSITIVE_INFINITY;
        for (Place p : places) {
            double d = Haversine.meters(lat, lon, p.lat(), p.lon());
            if (d < bestMeters) {
                bestMeters = d;
                best = p.name();
            }
        }
        return best;
    }

    private record Found(long id, String name, double lat, double lon) {}

    /** Every tagged point and every way that has key=value. */
    private static List<Found> find(OsmData data, String key, String value) {
        List<Found> result = new ArrayList<>();
        for (OsmData.Point p : data.points()) {
            if (value.equals(p.tags().get(key))) {
                result.add(new Found(p.id(), p.tags().getOrDefault("name", ""), p.lat(), p.lon()));
            }
        }
        for (OsmData.Way w : data.ways()) {
            Map<String, String> tags = w.tags();
            if (!value.equals(tags.get(key))) {
                continue;
            }
            double lat = 0;
            double lon = 0;
            int n = 0;
            for (long id : w.nodeIds()) {
                double[] p = data.nodes().get(id);
                if (p != null) {
                    lat += p[0];
                    lon += p[1];
                    n++;
                }
            }
            if (n > 0) {
                // Negative id: in OSM a way and a node may have the same number.
                result.add(new Found(-w.id(), tags.getOrDefault("name", ""), lat / n, lon / n));
            }
        }
        return result;
    }
}
