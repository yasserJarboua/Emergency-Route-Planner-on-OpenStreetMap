package com.erp.algo;
import com.erp.core.Edge;
import com.erp.core.GraphOverlay;
import com.erp.core.PathFinder;
import com.erp.core.RoadGraph;
import com.erp.core.Route;
import com.erp.core.SearchObserver;
import com.erp.geo.Haversine;
import java.util.Arrays;
import java.util.Comparator;
import java.util.PriorityQueue;
import java.util.function.IntToDoubleFunction;

public final class AStar implements PathFinder{
    @Override
    public Route find(RoadGraph g, GraphOverlay o, int from, int to, SearchObserver obs) {
        double goalLat=g.lat(to);
        double goalLon=g.lon(to);
        double maxSpeed=g.maxSpeedMps();
        return search(g,o,from,to,obs,node -> Haversine.meters(g.lat(node),g.lon(node),goalLat,goalLon)/maxSpeed);
    }
    public static Route search(RoadGraph g,GraphOverlay o,int from,int to,SearchObserver obs, IntToDoubleFunction heuristic){
        int n=g.nodeCount();
        double[] dist=new double[n];
        Arrays.fill(dist,Double.POSITIVE_INFINITY);
        Edge[] parent=new Edge[n];
        boolean[] done=new boolean[n];
        PriorityQueue<double[]> queue=new PriorityQueue<>(Comparator.comparingDouble(a -> a[0]));
        dist[from]=0;
        queue.add(new double[] {heuristic.applyAsDouble(from),from});
        int visited=0;
        while (!queue.isEmpty()){
            int u = (int) queue.poll()[1];
            if (done[u]){
                continue;
            }
            done[u]=true;
            visited++;
            obs.nodeVisited(u, dist[u]);
            if (u == to){
                break;
            }
            for (Edge e : g.outgoing(u)){
                double w = o.cost(e);
                if (w == Double.POSITIVE_INFINITY || done[e.to()]){
                    continue;
                }
                double candidate=dist[u]+w;
                if (candidate<dist[e.to()]){
                    dist[e.to()]=candidate;
                    parent[e.to()]=e;
                    queue.add(new double[] {candidate+heuristic.applyAsDouble(e.to()),e.to()});
                    obs.edgeRelaxed(e);
                }
            }
            obs.frontierChanged(queue.size());
        }
        return done[to]?Dijkstra.backtrack(parent,from,to,o,visited):Route.notFound(visited);
    }
}
