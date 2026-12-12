package com.erp.ui.live;
import com.erp.core.Edge;
import com.erp.core.RoadGraph;
import com.erp.geo.Haversine;
import com.erp.overlay.ScenarioOverlay;

public final class RushHourTool{
    private RushHourTool(){}
    public static int apply(RoadGraph g, ScenarioOverlay overlay, double lat, double lon,double radiusMeters,double factor){
        int count=0;
        for (int n=0;n<g.nodeCount();n++){
            if (Haversine.meters(lat,lon,g.lat(n),g.lon(n))>radiusMeters){
                continue;
            }
            for(Edge e:g.outgoing(n)){
                if(Haversine.meters(lat,lon,g.lat(e.to()),g.lon(e.to()))<=radiusMeters){
                    overlay.slowDown(e.id(),factor);
                    count++;
                }
            }
        }
        return count;
    }
}
