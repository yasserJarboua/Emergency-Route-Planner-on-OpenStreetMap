package com.erp.osm;

import com.erp.core.Edge;
import com.erp.core.RoadGraph;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class SccFilter {

    private SccFilter() {}

    public static InMemoryRoadGraph largestComponent(RoadGraph g) {
        int n = g.nodeCount();
        int[] component = components(g);

        int[] size = new int[n + 1];
        for (int c : component) {
            size[c]++;
        }
        int best = 0;
        for (int c = 0; c < size.length; c++) {
            if (size[c] > size[best]) {
                best = c;
            }
        }

        int[] newIndex = new int[n];
        Arrays.fill(newIndex, -1);
        int kept = 0;
        for (int v = 0; v < n; v++) {
            if (component[v] == best) {
                newIndex[v] = kept++;
            }
        }
        double[] lat = new double[kept];
        double[] lon = new double[kept];
        List<Edge> edges = new ArrayList<>();
        for (int v = 0; v < n; v++) {
            if (newIndex[v] < 0) {
                continue;
            }
            lat[newIndex[v]] = g.lat(v);
            lon[newIndex[v]] = g.lon(v);
            for (Edge e : g.outgoing(v)) {
                if (newIndex[e.to()] >= 0) {
                    edges.add(new Edge(edges.size(), newIndex[v], newIndex[e.to()],
                            e.seconds(), e.meters(), e.streetName()));
                }
            }
        }
        return new InMemoryRoadGraph(lat, lon, edges);
    }

    static int[] components(RoadGraph g) {
        int n = g.nodeCount();

        int[] order = new int[n];
        int count = 0;
        boolean[] seen = new boolean[n];
        int[] stack = new int[n];
        int[] nextEdge = new int[n];
        for (int start = 0; start < n; start++) {
            if (seen[start]) {
                continue;
            }
            int top = 0;
            stack[top++] = start;
            seen[start] = true;
            while (top > 0) {
                int v = stack[top - 1];
                List<Edge> out = g.outgoing(v);
                if (nextEdge[v] < out.size()) {
                    int w = out.get(nextEdge[v]++).to();
                    if (!seen[w]) {
                        seen[w] = true;
                        stack[top++] = w;
                    }
                } else {
                    order[count++] = v;
                    top--;
                }
            }
        }

        int[] component = new int[n];
        Arrays.fill(component, -1);
        int current = 0;
        for (int i = n - 1; i >= 0; i--) {
            int start = order[i];
            if (component[start] >= 0) {
                continue;
            }
            int top = 0;
            stack[top++] = start;
            component[start] = current;
            while (top > 0) {
                int v = stack[--top];
                for (Edge e : g.incoming(v)) {
                    if (component[e.from()] < 0) {
                        component[e.from()] = current;
                        stack[top++] = e.from();
                    }
                }
            }
            current++;
        }
        return component;
    }
}
