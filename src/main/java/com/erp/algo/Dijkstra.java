package com.erp.algo;

import com.erp.core.Edge;
import com.erp.core.GraphOverlay;
import com.erp.core.PathFinder;
import com.erp.core.RoadGraph;
import com.erp.core.Route;
import com.erp.core.SearchObserver;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.PriorityQueue;
import java.util.function.IntPredicate;

public final class Dijkstra implements PathFinder {
    private record Arrival(int node, double seconds) {}

    @Override
    public Route find(RoadGraph graph, GraphOverlay overlay, int from, int to, SearchObserver observer) {
        return findFromAny(graph, overlay, List.of(from), to, observer);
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
}
