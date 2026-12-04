package com.erp.osm;

import com.erp.core.Edge;
import com.erp.core.RoadGraph;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The real RoadGraph: positions in two arrays, and for each node the list of
 * edges that leave it and the list of edges that arrive at it.
 */
public final class InMemoryRoadGraph implements RoadGraph {

    private final double[] lat;
    private final double[] lon;
    private final List<List<Edge>> out;
    private final List<List<Edge>> in;
    private final List<Edge> edges;
    private final double maxSpeedMps;

    /**
     * @param edges edge number i must have id i
     */
    public InMemoryRoadGraph(double[] lat, double[] lon, List<Edge> edges) {
        this.lat = lat;
        this.lon = lon;
        this.edges = List.copyOf(edges);
        this.out = new ArrayList<>(lat.length);
        this.in = new ArrayList<>(lat.length);
        for (int i = 0; i < lat.length; i++) {
            out.add(new ArrayList<>(3));
            in.add(new ArrayList<>(3));
        }
        double max = 0;
        for (int i = 0; i < edges.size(); i++) {
            Edge e = edges.get(i);
            if (e.id() != i) {
                throw new IllegalArgumentException("Edge at position " + i + " has id " + e.id());
            }
            out.get(e.from()).add(e);
            in.get(e.to()).add(e);
            max = Math.max(max, e.meters() / e.seconds());
        }
        this.maxSpeedMps = max;
    }

    @Override public int nodeCount() { return lat.length; }

    @Override public int edgeCount() { return edges.size(); }

    @Override public double lat(int node) { return lat[node]; }

    @Override public double lon(int node) { return lon[node]; }

    @Override public List<Edge> outgoing(int node) { return Collections.unmodifiableList(out.get(node)); }

    @Override public List<Edge> incoming(int node) { return Collections.unmodifiableList(in.get(node)); }

    @Override public double maxSpeedMps() { return maxSpeedMps; }

    /** All edges; the edge at position i has id i. */
    public List<Edge> edges() { return edges; }

    /**
     * Looks at every node and keeps the closest. Simple, and fast enough for a
     * district (a few tens of thousands of nodes, one call per click).
     */
    @Override
    public int nearestNode(double atLat, double atLon) {
        double lonScale = Math.cos(Math.toRadians(atLat));
        int best = -1;
        double bestDist = Double.POSITIVE_INFINITY;
        for (int n = 0; n < lat.length; n++) {
            double dLat = lat[n] - atLat;
            double dLon = (lon[n] - atLon) * lonScale;
            double d = dLat * dLat + dLon * dLon;
            if (d < bestDist) {
                bestDist = d;
                best = n;
            }
        }
        return best;
    }
}
