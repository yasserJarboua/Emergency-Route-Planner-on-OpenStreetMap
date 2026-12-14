package com.erp.ui.visualiser;
import com.erp.core.Edge;
import com.erp.core.MapLayer;
import com.erp.core.RoadGraph;
import com.erp.core.Route;
import com.erp.core.Viewport;
import com.erp.ui.map.ProjectedNodes;
import com.erp.ui.map.RoadLayer;
import java.util.List;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

public final class ExploredLayer implements MapLayer{
    /** Blue (early) to red (late), precomputed so drawing allocates no colours. */
    private static final Color[] PALETTE = new Color[64];
    static {
        for (int i = 0; i < PALETTE.length; i++) {
            PALETTE[i] = Color.hsb(240 - 240.0 * i / (PALETTE.length - 1), 0.9, 0.9);
        }
    }

    private final RoadGraph graph;
    private SearchRecorder recorder;
    private Route route;
    private int position = 0;
    private int start = -1;
    private int goal = -1;

    private final ProjectedNodes nodes;

    public ExploredLayer(RoadGraph graph) {
        this.graph=graph;
        this.nodes = new ProjectedNodes(graph);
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
            // Edges arrive roughly in time order, so consecutive edges share a colour bucket:
            // batch each run into one path instead of one strokeLine (and one Color) per edge.
            int bucket = -1;
            for (int i = 0; i<shown; i++) {
                SearchRecorder.Event event=events.get(i);
                if (event.isVisit()) {
                    visited[event.node()]=true;
                } else {
                    Edge e=event.edge();
                    reached[e.to()] = true;
                    int b = (int) Math.round((PALETTE.length - 1) * Math.min(1, event.seconds() / max));
                    if (b != bucket) {
                        if (bucket >= 0) {
                            gc.stroke();
                        }
                        bucket = b;
                        gc.setStroke(PALETTE[b]);
                        gc.beginPath();
                    }
                    nodes.addEdge(gc, vp, e);
                }
            }
            if (bucket >= 0) {
                gc.stroke();
            }
            if (shown < events.size()){
                gc.setFill(Color.rgb(255, 235, 0));
                for (int n = 0; n < reached.length; n++) {
                    if (reached[n] && !visited[n]) {
                        gc.fillOval(nodes.x(vp, n) - 3, nodes.y(vp, n) - 3, 6, 6);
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
