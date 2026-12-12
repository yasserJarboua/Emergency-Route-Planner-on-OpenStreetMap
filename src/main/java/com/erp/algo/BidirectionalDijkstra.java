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

/**
 * Bidirectional Dijkstra: one search forward from the start and one search
 * backward from the goal (following incoming edges), taking turns.
 *
 * Two small circles that meet in the middle cover less area than one big circle,
 * so fewer nodes are visited.
 *
 * Every time an edge connects a node reached by one search to a node reached by
 * the other, we have a complete route; we remember the best one ("best", "meet").
 * We can stop when the smallest time waiting in the forward queue plus the smallest
 * time waiting in the backward queue is at least "best": no better route can appear.
 * Note that the first node finished by both searches is NOT always on the best route,
 * which is why the stop test is on the queues.
 */
public final class BidirectionalDijkstra implements PathFinder {

    @Override
    public Route find(RoadGraph g, GraphOverlay o, int from, int to, SearchObserver obs) {
        if (from == to) {
            return new Route(List.of(), 0, 1);
        }
        int n = g.nodeCount();
        double[] distF = new double[n];
        double[] distB = new double[n];
        Arrays.fill(distF, Double.POSITIVE_INFINITY);
        Arrays.fill(distB, Double.POSITIVE_INFINITY);
        Edge[] parentF = new Edge[n];     // edge by which the forward search arrived
        Edge[] parentB = new Edge[n];     // edge by which the node continues towards the goal
        boolean[] doneF = new boolean[n];
        boolean[] doneB = new boolean[n];
        PriorityQueue<double[]> queueF = new PriorityQueue<>(Comparator.comparingDouble(a -> a[0]));
        PriorityQueue<double[]> queueB = new PriorityQueue<>(Comparator.comparingDouble(a -> a[0]));

        distF[from] = 0;
        distB[to] = 0;
        queueF.add(new double[] {0, from});
        queueB.add(new double[] {0, to});

        double best = Double.POSITIVE_INFINITY;
        int meet = -1;
        int visited = 0;

        while (!queueF.isEmpty() && !queueB.isEmpty()) {
            if (queueF.peek()[0] + queueB.peek()[0] >= best) {
                break;
            }
            boolean forward = queueF.peek()[0] <= queueB.peek()[0];
            if (forward) {
                int u = (int) queueF.poll()[1];
                if (doneF[u]) {
                    continue;
                }
                doneF[u] = true;
                visited++;
                obs.nodeVisited(u, distF[u]);
                for (Edge e : g.outgoing(u)) {
                    double w = o.cost(e);
                    if (w == Double.POSITIVE_INFINITY) {
                        continue;
                    }
                    int v = e.to();
                    if (distF[u] + w < distF[v]) {
                        distF[v] = distF[u] + w;
                        parentF[v] = e;
                        queueF.add(new double[] {distF[v], v});
                        obs.edgeRelaxed(e);
                    }
                    if (distF[v] + distB[v] < best) {
                        best = distF[v] + distB[v];
                        meet = v;
                    }
                }
            } else {
                int u = (int) queueB.poll()[1];
                if (doneB[u]) {
                    continue;
                }
                doneB[u] = true;
                visited++;
                obs.nodeVisited(u, distB[u]);
                for (Edge e : g.incoming(u)) {
                    double w = o.cost(e);
                    if (w == Double.POSITIVE_INFINITY) {
                        continue;
                    }
                    int v = e.from();
                    if (distB[u] + w < distB[v]) {
                        distB[v] = distB[u] + w;
                        parentB[v] = e;
                        queueB.add(new double[] {distB[v], v});
                        obs.edgeRelaxed(e);
                    }
                    if (distF[v] + distB[v] < best) {
                        best = distF[v] + distB[v];
                        meet = v;
                    }
                }
            }
            obs.frontierChanged(queueF.size() + queueB.size());
        }

        if (meet < 0) {
            return Route.notFound(visited);
        }
        // start ... meet (walk the forward parents backwards), then meet ... goal.
        List<Edge> edges = new ArrayList<>();
        for (int v = meet; v != from; v = parentF[v].from()) {
            edges.add(parentF[v]);
        }
        Collections.reverse(edges);
        for (int v = meet; v != to; v = parentB[v].to()) {
            edges.add(parentB[v]);
        }
        return new Route(edges, Dijkstra.totalSeconds(edges, o), visited);
    }
}
