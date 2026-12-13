package com.erp.algo;

import com.erp.core.Edge;
import com.erp.core.GraphOverlay;
import com.erp.core.PathFinder;
import com.erp.core.RoadGraph;
import com.erp.core.Route;
import com.erp.core.SearchObserver;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;

public final class BidirectionalDijkstra implements PathFinder {

    @Override
    public Route find(RoadGraph g, GraphOverlay o, int from, int to, SearchObserver obs) {
        if (from == to) {
            return new Route(List.of(), 0, 1);
        }
        Frontier forward = new Frontier(g, o, from, true);
        Frontier backward = new Frontier(g, o, to, false);
        Meeting meeting = new Meeting();
        int visited = 0;

        while (!forward.isEmpty() && !backward.isEmpty()
                && forward.nextDistance() + backward.nextDistance() < meeting.length) {
            boolean forwardTurn = forward.nextDistance() <= backward.nextDistance();
            Frontier side = forwardTurn ? forward : backward;
            Frontier other = forwardTurn ? backward : forward;
            if (side.settleNext(other, meeting, obs)) {
                visited++;
                obs.frontierChanged(forward.size() + backward.size());
            }
        }

        if (meeting.node < 0) {
            return Route.notFound(visited);
        }
        List<Edge> edges = forward.pathFrom(meeting.node);
        Collections.reverse(edges);
        edges.addAll(backward.pathFrom(meeting.node));
        return new Route(edges, Dijkstra.totalSeconds(edges, o), visited);
    }

    private static final class Meeting {
        private double length = Double.POSITIVE_INFINITY;
        private int node = -1;

        void offer(int candidate, double candidateLength) {
            if (candidateLength < length) {
                length = candidateLength;
                node = candidate;
            }
        }
    }

    private static final class Frontier {
        private final RoadGraph graph;
        private final GraphOverlay overlay;
        private final int source;
        private final boolean forward;
        private final double[] dist;
        private final Edge[] parent;
        private final boolean[] done;
        private final PriorityQueue<double[]> queue = new PriorityQueue<>(Comparator.comparingDouble(a -> a[0]));

        Frontier(RoadGraph graph, GraphOverlay overlay, int source, boolean forward) {
            this.graph = graph;
            this.overlay = overlay;
            this.source = source;
            this.forward = forward;
            int n = graph.nodeCount();
            dist = new double[n];
            parent = new Edge[n];
            done = new boolean[n];
            Arrays.fill(dist, Double.POSITIVE_INFINITY);
            dist[source] = 0;
            queue.add(new double[] {0, source});
        }

        boolean isEmpty() {
            return queue.isEmpty();
        }

        double nextDistance() {
            return queue.peek()[0];
        }

        int size() {
            return queue.size();
        }

        boolean settleNext(Frontier other, Meeting meeting, SearchObserver obs) {
            int u = (int) queue.poll()[1];
            if (done[u]) {
                return false;
            }
            done[u] = true;
            obs.nodeVisited(u, dist[u]);
            for (Edge e : forward ? graph.outgoing(u) : graph.incoming(u)) {
                double w = overlay.cost(e);
                if (w == Double.POSITIVE_INFINITY) {
                    continue;
                }
                int v = forward ? e.to() : e.from();
                if (dist[u] + w < dist[v]) {
                    dist[v] = dist[u] + w;
                    parent[v] = e;
                    queue.add(new double[] {dist[v], v});
                    obs.edgeRelaxed(e);
                }
                meeting.offer(v, dist[v] + other.dist[v]);
            }
            return true;
        }

        List<Edge> pathFrom(int node) {
            List<Edge> edges = new ArrayList<>();
            for (int v = node; v != source; v = forward ? parent[v].from() : parent[v].to()) {
                edges.add(parent[v]);
            }
            return edges;
        }
    }
}
