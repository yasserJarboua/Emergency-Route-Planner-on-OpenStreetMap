package com.erp.ui.visualiser;
import com.erp.core.Edge;
import com.erp.core.MapLayer;
import com.erp.core.RoadGraph;
import com.erp.core.Route;
import com.erp.core.Viewport;
import com.erp.ui.map.RoadLayer;
import java.util.List;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

public final class ExploredLayer implements MapLayer{
    private final RoadGraph graph;
    private SearchRecorder recorder;
    private Route route;
    private int position = 0;
    private int start = -1;
    private int goal = -1;

    public ExploredLayer(RoadGraph graph) {
        this.graph=graph;
    }

    public void setEndpoints(int start, int goal){
        this.start = start;
        this.goal = goal;
    }

    public void setSearch(SearchRecorder recorder, Route route){
        this.recorder = recorder;
        this.route = route;
        this.position = 0;
    }
    public void setPosition(int position){
        this.position = position;
    }
    @Override
    public void draw(GraphicsContext gc, Viewport vp){
        if (recorder != null) {
            List<SearchRecorder.Event> events=recorder.events();
            int shown=Math.min(position, events.size());
            double max = Math.max(1, recorder.maxSeconds());
            boolean[] reached = new boolean[graph.nodeCount()];
            boolean[] visited = new boolean[graph.nodeCount()];
            gc.setLineWidth(2.5);
            for (int i = 0; i<shown; i++) {
                SearchRecorder.Event event=events.get(i);
                if (event.isVisit()) {
                    visited[event.node()]=true;
                } else {
                    Edge e=event.edge();
                    reached[e.to()] = true;
                    gc.setStroke(Color.hsb(240 - 240 * Math.min(1, event.seconds() / max), 0.9, 0.9));
                    RoadLayer.strokeEdge(gc, vp, graph, e);
                }
            }
            if (shown < events.size()){
                gc.setFill(Color.rgb(255, 235, 0));
                for (int n = 0; n < reached.length; n++) {
                    if (reached[n] && !visited[n]) {
                        gc.fillOval(vp.toX(graph.lat(n), graph.lon(n)) - 3, vp.toY(graph.lat(n), graph.lon(n)) - 3, 6, 6);
                    }
                }
            } else if (route != null) {
                gc.setStroke(Color.BLACK);
                gc.setLineWidth(4);
                RoadLayer.strokeRoute(gc, vp, graph, route);
            }
        }
        dot(gc, vp, start, Color.rgb(30, 160, 60));
        dot(gc, vp, goal, Color.rgb(215, 30, 30));
    }
    private void dot(GraphicsContext gc, Viewport vp, int node, Color colour) {
        if (node < 0) {
            return;
        }
        double x = vp.toX(graph.lat(node), graph.lon(node));
        double y = vp.toY(graph.lat(node), graph.lon(node));
        gc.setFill(Color.WHITE);
        gc.fillOval(x - 8, y - 8, 16, 16);
        gc.setFill(colour);
        gc.fillOval(x - 6, y - 6, 12, 12);
    }
}
