package com.erp.osm;

import java.util.List;
import java.util.Map;

public record OsmData(Map<Long, double[]> nodes, List<Way> ways, List<Point> points) {

    public record Way(long id, List<Long> nodeIds, Map<String, String> tags) {}

    public record Point(long id, double lat, double lon, Map<String, String> tags) {}
}
