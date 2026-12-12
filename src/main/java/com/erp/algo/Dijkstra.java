package com.erp.algo;

import com.erp.core.Edge;
import com.erp.core.GraphOverlay;
import com.erp.core.PathFinder;
import com.erp.core.RoadGraph;
import com.erp.core.Route;
import com.erp.core.SearchObserver;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.PriorityQueue;
import java.util.function.IntPredicate;

public final class Dijkstra implements PathFinder {
    private record Arrival(int node, double seconds) {}

    /**
     * Result of a search that settles every node within a time limit.
     * {@code seconds[n]} is the travel time to node n ({@code +Infinity} when it is beyond the limit or
     * unreachable); {@code origin[n]} is the source node that reaches n first ({@code -1} when none does).
     */
    public record Tree(double[] seconds, int[] origin, int visitedNodes) {}

    @Override
    public Route find(RoadGraph graph, GraphOverlay overlay, int from, int to, SearchObserver observer) {
        return findFromAny(graph, overlay, List.of(from), to, observer);
    }

    /** Travel time of one edge under the overlay ({@code +Infinity} when the edge is closed). */
    public static double travelSeconds(GraphOverlay overlay, Edge edge) {
        if (overlay.isClosed(edge)) {
            return Double.POSITIVE_INFINITY;
        }
        return edge.seconds() / overlay.speedFactor(edge);
    }

    static double totalSeconds(List<Edge> edges, GraphOverlay o) {
        double total = 0;
        for (Edge e : edges) {
            total += o.cost(e);
        }
        return total;
    }

    /**
     * Rebuilds the route from {@code from} to {@code to} out of the parent edges of a search
     * ({@code parent[n]} = edge used to reach n). The total time is recomputed under the overlay.
     */
    public static Route backtrack(Edge[] parent, int from, int to, GraphOverlay overlay, int visitedNodes) {
        ArrayDeque<Edge> path = new ArrayDeque<>();
        double total = 0.0;
        for (int step = to; step != from; step = parent[step].from()) {
            if (parent[step] == null) {
                throw new IllegalArgumentException("Node " + to + " was not reached from " + from);
            }
            path.addFirst(parent[step]);
            total += travelSeconds(overlay, parent[step]);
        }
        return new Route(List.copyOf(path), total, visitedNodes);
    }

    /**
     * Settles every node reachable within {@code limitSeconds} from any of the sources (multi-source).
     * With {@code reverse = true} the edges are followed backwards, so the times are "to the sources"
     * instead of "from the sources".
     */
    public static Tree tree(RoadGraph graph, GraphOverlay overlay, int[] sourceNodes, double limitSeconds,
                            boolean reverse) {
        int nodeCount = graph.nodeCount();
        List<List<Edge>> incoming = reverse ? incomingEdges(graph) : null;
        double[] best = new double[nodeCount];
        Arrays.fill(best, Double.POSITIVE_INFINITY);
        int[] origin = new int[nodeCount];
        Arrays.fill(origin, -1);
        boolean[] settled = new boolean[nodeCount];

        PriorityQueue<Arrival> queue = new PriorityQueue<>(Comparator.comparingDouble(Arrival::seconds));
        for (int source : sourceNodes) {
            Objects.checkIndex(source, nodeCount);
            if (origin[source] == -1) {
                best[source] = 0.0;
                origin[source] = source;
                queue.add(new Arrival(source, 0.0));
            }
        }
        int visited = 0;
        while (!queue.isEmpty()) {
            Arrival current = queue.remove();
            int node = current.node();
            if (settled[node] || current.seconds() > best[node]) {
                continue;
            }
            if (current.seconds() > limitSeconds) {
                break;
            }
            settled[node] = true;
            visited++;
            List<Edge> edges = reverse ? incoming.get(node) : graph.outgoing(node);
            for (Edge edge : edges) {
                int next = reverse ? edge.from() : edge.to();
                double seconds = current.seconds() + travelSeconds(overlay, edge);
                if (seconds < best[next]) {
                    best[next] = seconds;
                    origin[next] = origin[node];
                    queue.add(new Arrival(next, seconds));
                }
            }
        }
        for (int n = 0; n < nodeCount; n++) {
            if (!settled[n]) {
                best[n] = Double.POSITIVE_INFINITY;
                origin[n] = -1;
            }
        }
        return new Tree(best, origin, visited);
    }

    static Route findFromAny(RoadGraph graph, GraphOverlay overlay, Collection<Integer> sourceNodes,
                             int to, SearchObserver observer) {
        Objects.checkIndex(to, graph.nodeCount());
        return search(graph, overlay, sourceNodes, node -> node == to, observer);
    }

    /** One start, many possible targets: stops at the first target it settles (the fastest one). */
    static Route findToAny(RoadGraph graph, GraphOverlay overlay, int from, Collection<Integer> targetNodes,
                           SearchObserver observer) {
        int nodeCount = graph.nodeCount();
        Objects.checkIndex(from, nodeCount);
        if (targetNodes.isEmpty()) {
            return new Route(List.of(), Double.POSITIVE_INFINITY, 0);
        }
        boolean[] isTarget = new boolean[nodeCount];
        for (int target : targetNodes) {
            Objects.checkIndex(target, nodeCount);
            isTarget[target] = true;
        }
        return search(graph, overlay, List.of(from), node -> isTarget[node], observer);
    }

    private static Route search(RoadGraph graph, GraphOverlay overlay, Collection<Integer> sourceNodes,
                                IntPredicate isTarget, SearchObserver observer) {
        int nodeCount = graph.nodeCount();

        double[] bestTime = new double[nodeCount];
        Arrays.fill(bestTime, Double.POSITIVE_INFINITY);
        Edge[] previous = new Edge[nodeCount];

        PriorityQueue<Arrival> queue = new PriorityQueue<>(Comparator.comparingDouble(Arrival::seconds));
        for (int source : sourceNodes) {
            Objects.checkIndex(source, nodeCount);
            if (bestTime[source] != 0.0) {
                bestTime[source] = 0.0;
                queue.add(new Arrival(source, 0.0));
            }
        }
        int visitedNodes = 0;
        int frontierSize = queue.size();
        observer.frontierChanged(frontierSize);

        while (!queue.isEmpty()) {
            Arrival current = queue.remove();
            int node = current.node();
            if (current.seconds() > bestTime[node]) {
                continue;
            }
            frontierSize--;
            observer.frontierChanged(frontierSize);
            visitedNodes++;
            observer.nodeVisited(node, current.seconds());
            if (isTarget.test(node)) {
                ArrayDeque<Edge> path = new ArrayDeque<>();
                for (int step = node; previous[step] != null; step = previous[step].from()) {
                    path.addFirst(previous[step]);
                }
                return new Route(List.copyOf(path), current.seconds(), visitedNodes);
            }

            for (Edge edge : graph.outgoing(node)) {
                if (overlay.isClosed(edge)) {
                    continue;
                }
                int next = edge.to();
                double seconds = current.seconds() + edge.seconds() / overlay.speedFactor(edge);
                if (seconds < bestTime[next]) {
                    boolean firstArrival = bestTime[next] == Double.POSITIVE_INFINITY;
                    bestTime[next] = seconds;
                    previous[next] = edge;
                    queue.add(new Arrival(next, seconds));
                    observer.edgeRelaxed(edge);
                    if (firstArrival) {
                        frontierSize++;
                        observer.frontierChanged(frontierSize);
                    }
                }
            }
        }
        return new Route(List.of(), Double.POSITIVE_INFINITY, visitedNodes);
    }

    private static List<List<Edge>> incomingEdges(RoadGraph graph) {
        List<List<Edge>> incoming = new ArrayList<>(graph.nodeCount());
        for (int n = 0; n < graph.nodeCount(); n++) {
            incoming.add(new ArrayList<>());
        }
        for (int n = 0; n < graph.nodeCount(); n++) {
            for (Edge edge : graph.outgoing(n)) {
                incoming.get(edge.to()).add(edge);
            }
        }
        return incoming;
    }
}
