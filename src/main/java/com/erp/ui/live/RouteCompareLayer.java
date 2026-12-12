package com.erp.ui.live;
import com.erp.core.MapLayer;
import com.erp.core.RoadGraph;
import com.erp.core.Route;
import com.erp.core.Viewport;
import com.erp.ui.map.RoadLayer;
import java.util.List;
import java.util.Objects;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

public final class RouteCompareLayer implements MapLayer{
    private final RoadGraph graph;
    private List<Route> oldRoutes=List.of();
    private List<Route> newRoutes=List.of();
    public RouteCompareLayer(RoadGraph graph){
        this.graph = graph;
    }
    public void showOld(List<Route> routes){
        this.oldRoutes=foundOnly(routes);
    }
    public void showNew(List<Route> routes){
        this.newRoutes=foundOnly(routes);
    }
    public void clear(){
        oldRoutes=List.of();
        newRoutes=List.of();
    }
    @Override
    public void draw(GraphicsContext gc, Viewport vp){
        gc.setStroke(Color.rgb(60,60,60,0.85));
        gc.setLineWidth(4);
        gc.setLineDashes(9,7);
        for (Route r:oldRoutes){
            RoadLayer.strokeRoute(gc,vp,graph,r);
        }
        gc.setLineDashes((double[]) null);
        gc.setStroke(Color.rgb(20,90,220));
        gc.setLineWidth(4);
        for (Route r:newRoutes){
            RoadLayer.strokeRoute(gc,vp,graph,r);
        }
    }
    private static List<Route> foundOnly(List<Route> routes){
        return routes.stream().filter(Objects::nonNull).filter(Route::found).toList();
    }
}
