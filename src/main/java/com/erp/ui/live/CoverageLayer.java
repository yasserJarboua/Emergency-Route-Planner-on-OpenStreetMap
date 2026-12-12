package com.erp.ui.live;
import com.erp.core.Edge;
import com.erp.core.MapLayer;
import com.erp.core.RoadGraph;
import com.erp.core.Viewport;
import com.erp.coverage.ReachableArea;
import com.erp.ui.map.RoadLayer;
import java.util.HashMap;
import java.util.Map;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

public final class CoverageLayer implements MapLayer{
    private static final Color[] STATION_COLOURS={
        Color.rgb(0,150,136,0.7),
        Color.rgb(156, 39, 176, 0.7),
        Color.rgb(63, 81, 181, 0.7),
        Color.rgb(121,85,72,0.7),
        Color.rgb(0, 137, 123, 0.7),
        Color.rgb(233, 30, 99, 0.7),
        Color.rgb(104,159,56,0.7),
        Color.rgb(2, 119, 189, 0.7)};
    private final RoadGraph graph;
    private final Map<Integer, Integer> colourIndex=new HashMap<>();
    private ReachableArea area;
    private int suggestedNode=-1;
    public CoverageLayer(RoadGraph graph){
        this.graph=graph;
    }
    public void show(ReachableArea area, int[] stationNodes){
        this.area=area;
        colourIndex.clear();
        for(int i=0;i<stationNodes.length;i++) {
            colourIndex.putIfAbsent(stationNodes[i],i);
        }
    }
    public void showSuggestion(int node){
        this.suggestedNode=node;
    }
    public void clear(){
        area=null;
        colourIndex.clear();
        suggestedNode=-1;
    }
    @Override
    public void draw(GraphicsContext gc, Viewport vp){
        if (area!=null){
            gc.setLineWidth(4);
            for(int n=0;n<graph.nodeCount();n++){
                for (Edge e:graph.outgoing(n)){
                    int station=area.stationOf(e);
                    if (station>=0){
                        int index=colourIndex.getOrDefault(station,0);
                        gc.setStroke(STATION_COLOURS[index % STATION_COLOURS.length]);
                        RoadLayer.strokeEdge(gc,vp,graph,e);
                    }
                }
            }
        }
        if(suggestedNode>=0){
            double x=vp.toX(graph.lat(suggestedNode),graph.lon(suggestedNode));
            double y=vp.toY(graph.lat(suggestedNode),graph.lon(suggestedNode));
            gc.setFill(Color.rgb(255,214,0));
            gc.fillOval(x-11,y-11,22,22);
            gc.setStroke(Color.BLACK);
            gc.setLineWidth(2.5);
            gc.strokeOval(x-11,y-11,22,22);
            gc.strokeLine(x-6,y,x+6,y);
            gc.strokeLine(x,y-6,x,y+6);
        }
    }
}
