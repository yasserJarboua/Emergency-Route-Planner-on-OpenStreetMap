package com.erp.osm;

import com.erp.core.Edge;
import com.erp.geo.Haversine;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Turns the streets of an OSM file into a weighted directed graph.
 *
 * For every drivable way, each pair of consecutive points becomes one edge
 * (one-way street) or two edges (two-way street). The weight is a travel time:
 * length in metres divided by the speed of the street.
 *
 * Every point of a road becomes a graph node, not only the crossings. A crossing
 * is simply a node used by several streets. This keeps curved streets exact on the map.
 */
public final class GraphBuilder {

    private GraphBuilder() {}

    /** The graph used by the application: built, then cleaned of its dead parts. */
    public static InMemoryRoadGraph build(OsmData data) {
        return SccFilter.largestComponent(buildRaw(data));
    }

    /** The graph before the dead parts are removed. */
    public static InMemoryRoadGraph buildRaw(OsmData data) {
        Map<Long, Integer> indexOf = new HashMap<>();   // OSM node id -> graph node number
        List<double[]> positions = new ArrayList<>();
        List<Edge> edges = new ArrayList<>();

        for (OsmData.Way way : data.ways()) {
            Map<String, String> tags = way.tags();
            RoadType type = RoadType.fromHighwayTag(tags.get("highway"));
            if (type == null || isForbidden(tags)) {
                continue;
            }
            double mps = SpeedDefaults.kmh(type, tags.get("maxspeed")) / 3.6;
            String name = tags.getOrDefault("name", tags.getOrDefault("ref", ""));

            String oneway = tags.getOrDefault("oneway", "");
            boolean roundabout = "roundabout".equals(tags.get("junction"));
            boolean backwardOnly = oneway.equals("-1") || oneway.equals("reverse");
            boolean forwardOnly = oneway.equals("yes") || oneway.equals("true") || oneway.equals("1")
                    || (oneway.isEmpty() && (roundabout || type == RoadType.MOTORWAY));

            List<Long> ids = way.nodeIds();
            for (int i = 0; i + 1 < ids.size(); i++) {
                double[] a = data.nodes().get(ids.get(i));
                double[] b = data.nodes().get(ids.get(i + 1));
                if (a == null || b == null || ids.get(i).equals(ids.get(i + 1))) {
                    continue;   // the extract was cut here: the point is outside the downloaded box
                }
                int from = index(ids.get(i), a, indexOf, positions);
                int to = index(ids.get(i + 1), b, indexOf, positions);
                double meters = Math.max(0.1, Haversine.meters(a[0], a[1], b[0], b[1]));
                double seconds = meters / mps;
                if (!backwardOnly) {
                    edges.add(new Edge(edges.size(), from, to, seconds, meters, name));
                }
                if (!forwardOnly) {
                    edges.add(new Edge(edges.size(), to, from, seconds, meters, name));
                }
            }
        }

        double[] lat = new double[positions.size()];
        double[] lon = new double[positions.size()];
        for (int i = 0; i < lat.length; i++) {
            lat[i] = positions.get(i)[0];
            lon[i] = positions.get(i)[1];
        }
        return new InMemoryRoadGraph(lat, lon, edges);
    }

    private static boolean isForbidden(Map<String, String> tags) {
        String access = tags.getOrDefault("access", "");
        return access.equals("no") || access.equals("private") || "yes".equals(tags.get("area"));
    }

    private static int index(long osmId, double[] position, Map<Long, Integer> indexOf, List<double[]> positions) {
        Integer known = indexOf.get(osmId);
        if (known != null) {
            return known;
        }
        positions.add(position);
        indexOf.put(osmId, positions.size() - 1);
        return positions.size() - 1;
    }
}
