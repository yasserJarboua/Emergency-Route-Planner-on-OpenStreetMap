package com.erp.algo;

import com.erp.core.Edge;
import com.erp.core.RoadGraph;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;

public final class Landmarks {
    private final RoadGraph graph;
    private final int[] nodes;
    private final double[][] fromLandmark;
    private final double[][] toLandmark;

    private Landmarks(RoadGraph graph, int[] nodes, double[][] fromLandmark, double[][] toLandmark) {
        this.graph = graph;
        this.nodes = nodes;
        this.fromLandmark = fromLandmark;
        this.toLandmark = toLandmark;
    }

    public static Landmarks select(RoadGraph graph, int count) {
        int n = graph.nodeCount();
        List<List<Edge>> incoming = incomingEdges(graph);
        List<Integer> chosen = new ArrayList<>();
        List<double[]> from = new ArrayList<>();
        List<double[]> to = new ArrayList<>();
        if (n > 0 && count > 0) {
            double[] nearest = new double[n];
            Arrays.fill(nearest, Double.POSITIVE_INFINITY);
            int next = farthest(travelTimes(graph, null, 0), chosen);
            while (next >= 0 && chosen.size() < count) {
                double[] forward = travelTimes(graph, null, next);
                double[] backward = travelTimes(graph, incoming, next);
                chosen.add(next);
                from.add(forward);
                to.add(backward);
                for (int node = 0; node < n; node++) {
                    nearest[node] = Math.min(nearest[node], Math.min(forward[node], backward[node]));
                }
                next = farthest(nearest, chosen);
            }
        }
        return new Landmarks(graph, chosen.stream().mapToInt(Integer::intValue).toArray(),
                from.toArray(new double[0][]), to.toArray(new double[0][]));
    }

    public int[] nodes() {
        return nodes.clone();
    }

    public boolean isFor(RoadGraph graph) {
        return this.graph == graph;
    }

    public double lowerBound(int node, int goal) {
        double best = 0;
        for (int i = 0; i < nodes.length; i++) {
            double[] from = fromLandmark[i];
            double[] to = toLandmark[i];
            if (from[goal] < Double.POSITIVE_INFINITY && from[node] < Double.POSITIVE_INFINITY) {
                best = Math.max(best, from[goal] - from[node]);
            }
            if (to[node] < Double.POSITIVE_INFINITY && to[goal] < Double.POSITIVE_INFINITY) {
                best = Math.max(best, to[node] - to[goal]);
            }
        }
        return best;
    }

    private static int farthest(double[] seconds, List<Integer> chosen) {
        int best = -1;
        for (int node = 0; node < seconds.length; node++) {
            if (seconds[node] < Double.POSITIVE_INFINITY && seconds[node] > 0 && !chosen.contains(node)
                    && (best < 0 || seconds[node] > seconds[best])) {
                best = node;
            }
        }
        return best;
    }

    private static double[] travelTimes(RoadGraph graph, List<List<Edge>> incoming, int source) {
        double[] seconds = new double[graph.nodeCount()];
        Arrays.fill(seconds, Double.POSITIVE_INFINITY);
        boolean[] done = new boolean[graph.nodeCount()];
        PriorityQueue<double[]> queue = new PriorityQueue<>(Comparator.comparingDouble(entry -> entry[0]));
        seconds[source] = 0;
        queue.add(new double[] {0, source});
        while (!queue.isEmpty()) {
            int node = (int) queue.poll()[1];
            if (done[node]) {
                continue;
            }
            done[node] = true;
            List<Edge> edges = incoming == null ? graph.outgoing(node) : incoming.get(node);
            for (Edge edge : edges) {
                int next = incoming == null ? edge.to() : edge.from();
                double candidate = seconds[node] + edge.seconds();
                if (candidate < seconds[next]) {
                    seconds[next] = candidate;
                    queue.add(new double[] {candidate, next});
                }
            }
        }
        return seconds;
    }

    private static List<List<Edge>> incomingEdges(RoadGraph graph) {
        List<List<Edge>> incoming = new ArrayList<>(graph.nodeCount());
        for (int node = 0; node < graph.nodeCount(); node++) {
            incoming.add(new ArrayList<>());
        }
        for (int node = 0; node < graph.nodeCount(); node++) {
            for (Edge edge : graph.outgoing(node)) {
                incoming.get(edge.to()).add(edge);
            }
        }
        return incoming;
    }
}
