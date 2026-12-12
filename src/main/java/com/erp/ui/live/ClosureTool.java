package com.erp.ui.live;
import com.erp.core.Edge;
import com.erp.core.RoadGraph;
import com.erp.overlay.ScenarioOverlay;

public final class ClosureTool{
    private ClosureTool(){}
    public static Edge toggle(RoadGraph g, ScenarioOverlay overlay, double lat, double lon){
        Edge edge=nearestEdge(g, lat, lon);
        if (edge==null){
            return null;
        }
        if (overlay.isClosed(edge)){
            overlay.openStreet(g, edge);
        } else{
            overlay.closeStreet(g, edge);
        }
        return edge;
    }
    public static Edge nearestEdge(RoadGraph g, double lat, double lon){
        double scale=Math.cos(Math.toRadians(lat));
        Edge best=null;
        double bestDistance=Double.POSITIVE_INFINITY;
        for (int n=0;n<g.nodeCount();n++){
            for(Edge e:g.outgoing(n)){
                double d=squaredDistanceToSegment(lon*scale,lat,g.lon(e.from())*scale,g.lat(e.from()),g.lon(e.to())*scale,g.lat(e.to()));
                if (d<bestDistance){
                    bestDistance=d;
                    best=e;
                }
            }
        }
        return best;
    }
    static double squaredDistanceToSegment(double px,double py,double ax,double ay,double bx,double by){
        double dx=bx-ax;
        double dy=by-ay;
        double lengthSquared=dx*dx+dy*dy;
        double t=lengthSquared==0?0:((px-ax)*dx+(py-ay)*dy)/lengthSquared;
        t=Math.max(0,Math.min(1,t));
        double cx=ax+t*dx-px;
        double cy=ay+t*dy-py;
        return cx*cx+cy*cy;
    }
}
