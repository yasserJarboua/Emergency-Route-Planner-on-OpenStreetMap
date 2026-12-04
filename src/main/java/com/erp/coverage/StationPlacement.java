package com.erp.coverage;
import com.erp.core.Edge;
import com.erp.core.GraphOverlay;
import com.erp.core.RoadGraph;
import java.util.LinkedHashSet;
import java.util.Set;

public final class StationPlacement{
    private StationPlacement(){

    }
    public record Result(int node, double gainedMeters){

    }
    public static Result best(RoadGraph g, GraphOverlay o, int[] existingStationNodes, int[] candidateNodes, double limitSeconds){
        ReachableArea today = new ReachableArea(g, o, existingStationNodes, limitSeconds);
        int bestNode=-1;
        double bestGain=-1;
        for (int candidate : candidateNodes){
            ReachableArea withCandidate=new ReachableArea(g, o, new int[] {candidate}, limitSeconds);
            double gain=0;
            for (int n = 0; n < g.nodeCount(); n++){
                for (Edge e : g.outgoing(n)){
                    if (!today.isCovered(e) && withCandidate.isCovered(e)){
                        gain+=e.meters();
                    }
                }
            }
            if (gain > bestGain){
                bestGain=gain;
                bestNode=candidate;
            }
        }
        return new Result(bestNode, Math.max(0, bestGain));
    }
    public static int[] gridCandidates(RoadGraph g, int rows, int columns){
        double minLat = Double.POSITIVE_INFINITY;
        double maxLat = Double.NEGATIVE_INFINITY;
        double minLon = Double.POSITIVE_INFINITY;
        double maxLon = Double.NEGATIVE_INFINITY;
        for (int n = 0; n < g.nodeCount(); n++){
            minLat = Math.min(minLat, g.lat(n));
            maxLat = Math.max(maxLat, g.lat(n));
            minLon = Math.min(minLon, g.lon(n));
            maxLon = Math.max(maxLon, g.lon(n));
        }
        Set<Integer> nodes=new LinkedHashSet<>();
        for (int r=0; r < rows; r++){
            for (int c = 0; c < columns; c++){
                double lat = minLat + (r + 0.5) * (maxLat-minLat)/rows;
                double lon = minLon + (c + 0.5) * (maxLon-minLon)/columns;
                nodes.add(g.nearestNode(lat, lon));
            }
        }
        return nodes.stream().mapToInt(Integer::intValue).toArray();
    }
}
