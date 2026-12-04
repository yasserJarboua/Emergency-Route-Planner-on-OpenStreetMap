package com.erp.coverage;
import com.erp.algo.Dijkstra;
import com.erp.core.Edge;
import com.erp.core.GraphOverlay;
import com.erp.core.RoadGraph;

public final class ReachableArea{
    public static final double EIGHT_MINUTES=8*60;
    private final RoadGraph graph;
    private final GraphOverlay overlay;
    private final double limitSeconds;
    private final Dijkstra.Tree tree;

    public ReachableArea(RoadGraph graph, GraphOverlay overlay,int[] stationNodes, double limitSeconds){
        this.graph=graph;
        this.overlay=overlay;
        this.limitSeconds=limitSeconds;
        this.tree=Dijkstra.tree(graph, overlay, stationNodes, limitSeconds, false);
    }
    public double seconds(int node){
        return tree.seconds()[node];
    }
    public boolean isCovered(Edge e){
        return tree.seconds()[e.from()] + overlay.cost(e)<=limitSeconds;
    }
    public int stationOf(Edge e){
        return isCovered(e) ? tree.origin()[e.from()] : -1;
    }
    public double coveredMeters(){
        double total=0;
        for (int n=0; n<graph.nodeCount();n++){
            for (Edge e : graph.outgoing(n)){
                if (isCovered(e)){
                    total+=e.meters();
                }
            }
        }
        return total;
    }
    public static double totalMeters(RoadGraph g){
        double total = 0;
        for (int n = 0; n < g.nodeCount(); n++){
            for (Edge e : g.outgoing(n)){
                total+=e.meters();
            }
        }
        return total;
    }
}
