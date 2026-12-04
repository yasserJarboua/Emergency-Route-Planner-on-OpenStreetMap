package com.erp.osm;

import java.util.List;
import java.util.Map;

/**
 * The raw content of an OSM XML file, before any graph is built.
 *
 * @param nodes  OSM node id -> {lat, lon}, for every node of the file
 * @param ways   every way (a road, a building outline, ...)
 * @param points only the nodes that carry tags (a hospital, a suburb name, ...)
 */
public record OsmData(Map<Long, double[]> nodes, List<Way> ways, List<Point> points) {

    public record Way(long id, List<Long> nodeIds, Map<String, String> tags) {}

    public record Point(long id, double lat, double lon, Map<String, String> tags) {}
}
