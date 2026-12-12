package com.erp.algo;

import com.erp.core.Edge;
import com.erp.core.GraphOverlay;
import com.erp.core.PathFinder;
import com.erp.core.RoadGraph;
import com.erp.core.Route;
import com.erp.core.SearchObserver;
import java.util.ArrayDeque;

public final class Bfs implements PathFinder {

    @Override
    public Route find(RoadGraph g, GraphOverlay o, int from, int to, SearchObserver obs) {
        int n = g.nodeCount();
        Edge[] parent = new Edge[n];
        int[] hops = new int[n];
        boolean[] seen = new boolean[n];
        ArrayDeque<Integer> queue = new ArrayDeque<>();

        seen[from] = true;
        queue.add(from);
        int visited = 0;

        while (!queue.isEmpty()) {
            int u = queue.poll();
            visited++;
            obs.nodeVisited(u, hops[u]);
            if (u == to) {
                return Dijkstra.backtrack(parent, from, to, o, visited);
            }
            for (Edge e : g.outgoing(u)) {
                if (o.cost(e) == Double.POSITIVE_INFINITY || seen[e.to()]) {
                    continue;
                }
                seen[e.to()] = true;
                parent[e.to()] = e;
                hops[e.to()] = hops[u] + 1;
                queue.add(e.to());
                obs.edgeRelaxed(e);
            }
            obs.frontierChanged(queue.size());
        }
        return Route.notFound(visited);
    }
}
