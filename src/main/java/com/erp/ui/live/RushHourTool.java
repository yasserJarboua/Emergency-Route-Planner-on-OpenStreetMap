package com.erp.ui.live;
import com.erp.core.Edge;
import com.erp.core.RoadGraph;
import com.erp.geo.Haversine;
import java.util.ArrayList;
import java.util.List;

public final class RushHourTool{
    private RushHourTool(){}
    public static List<Edge> edgesAround(RoadGraph g, double lat, double lon, double radiusMeters){
        List<Edge> inside=new ArrayList<>();
        for (int n=0;n<g.nodeCount();n++){
            if (Haversine.meters(lat,lon,g.lat(n),g.lon(n))>radiusMeters){
                continue;
            }
            for(Edge e:g.outgoing(n)){
                if(Haversine.meters(lat,lon,g.lat(e.to()),g.lon(e.to()))<=radiusMeters){
                    inside.add(e);
                }
            }
        }
        return inside;
    }
}
