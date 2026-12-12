package com.erp.ui.visualiser;
import com.erp.algo.AStar;
import com.erp.algo.Dijkstra;
import com.erp.api.TileLoader;
import com.erp.core.GraphOverlay;
import com.erp.core.PathFinder;
import com.erp.core.RoadGraph;
import com.erp.core.Route;
import com.erp.core.SearchObserver;
import com.erp.ui.map.AttributionLayer;
import com.erp.ui.map.MapView;
import com.erp.ui.map.MercatorViewport;
import com.erp.ui.map.RoadLayer;
import com.erp.ui.map.TileLayer;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.Duration;


public final class VisualiserView extends BorderPane{
    private final TileLoader tiles;
    private final Consumer<String> onError;
    private final MercatorViewport viewport = new MercatorViewport();
    private final MapView left = new MapView(viewport);
    private final MapView right = new MapView(viewport);
    private final Label leftCounter = new Label("Dijkstra");
    private final Label rightCounter = new Label("A*");
    private final Label hint = new Label("Load an area first.");
    private final Slider speed = new Slider(1, 400, 40);

    private RoadGraph graph;
    private GraphOverlay overlay=GraphOverlay.EMPTY;
    private ExploredLayer leftLayer;
    private ExploredLayer rightLayer;
    private Side dijkstra;
    private Side aStar;
    private int start=-1;
    private int goal=-1;

    private record Side(SearchRecorder recorder, PlaybackController player, Route route, double millis){

    }
    public VisualiserView(TileLoader tiles, Consumer<String> onError){
        this.tiles = tiles;
        this.onError = onError;
        left.setOnViewChanged(right::redraw);
        right.setOnViewChanged(left::redraw);
        left.setOnMapClicked(this::clicked);
        right.setOnMapClicked(this::clicked);
        VBox leftBox = new VBox(4, new Label("Dijkstra: spreads in every direction"), left, leftCounter);
        VBox rightBox = new VBox(4, new Label("A*: heads towards the goal"), right, rightCounter);
        VBox.setVgrow(left, Priority.ALWAYS);
        VBox.setVgrow(right, Priority.ALWAYS);
        HBox.setHgrow(leftBox, Priority.ALWAYS);
        HBox.setHgrow(rightBox, Priority.ALWAYS);
        HBox maps = new HBox(8, leftBox, rightBox);
        maps.setPadding(new Insets(8));
        setCenter(maps);
        Button play = new Button("Play");
        play.setOnAction(e -> forBoth(PlaybackController::play));
        Button pause = new Button("Pause");
        pause.setOnAction(e -> forBoth(PlaybackController::pause));
        Button step = new Button("Step");
        step.setOnAction(e ->{
            forBoth(PlaybackController::step);
            refresh();
        });
        Button reset = new Button("Reset");
        reset.setOnAction(e -> {
            forBoth(PlaybackController::reset);
            refresh();
        });
        HBox controls = new HBox(8, play, pause, step, reset, new Label("Speed"), speed, hint);
        controls.setPadding(new Insets(8));
        setBottom(controls);
        Timeline timer = new Timeline(new KeyFrame(Duration.millis(33), e -> tick()));
        timer.setCycleCount(Animation.INDEFINITE);
        timer.play();
    }
    public void setArea(RoadGraph graph, GraphOverlay overlay, double minLat, double minLon,
                        double maxLat, double maxLon) {
        this.graph = graph;
        this.overlay = overlay;
        this.start = -1;
        this.goal = -1;
        this.dijkstra = null;
        this.aStar = null;
        leftLayer = new ExploredLayer(graph);
        rightLayer = new ExploredLayer(graph);
        left.setLayers(List.of(new TileLayer(tiles, left::redraw, onError), new RoadLayer(graph), leftLayer,
                new AttributionLayer()));
        right.setLayers(List.of(new TileLayer(tiles, right::redraw, onError), new RoadLayer(graph), rightLayer,
                new AttributionLayer()));
        viewport.fit(minLat, minLon, maxLat, maxLon);
        leftCounter.setText("Dijkstra");
        rightCounter.setText("A*");
        hint.setText("Click a start point on a map.");
        refresh();
    }

    private void clicked(double lat, double lon){
        if (graph==null){
            return;
        }
        int node=graph.nearestNode(lat, lon);
        if (start < 0 || goal >= 0){
            start = node;
            goal = -1;
            dijkstra = null;
            aStar = null;
            leftLayer.setSearch(null, null);
            rightLayer.setSearch(null, null);
            hint.setText("Now click the goal.");
        }
        else{
            goal=node;
            dijkstra = run(new Dijkstra());
            aStar = run(new AStar());
            leftLayer.setSearch(dijkstra.recorder(), dijkstra.route());
            rightLayer.setSearch(aStar.recorder(), aStar.route());
            forBoth(PlaybackController::play);
            hint.setText("Playing. Click again to choose a new start.");
        }
        leftLayer.setEndpoints(start, goal);
        rightLayer.setEndpoints(start, goal);
        refresh();
    }
    private Side run(PathFinder finder){
        SearchRecorder recorder = new SearchRecorder();
        Route route = finder.find(graph, overlay, start, goal, recorder);
        long best = Long.MAX_VALUE;
        for (int i = 0; i < 5; i++){
            long t0 = System.nanoTime();
            finder.find(graph, overlay, start, goal, SearchObserver.NONE);
            best = Math.min(best,System.nanoTime()-t0);
        }
        return new Side(recorder,new PlaybackController(recorder.events().size()), route,best/1e6);
    }
    private void forBoth(Consumer<PlaybackController> action){
        if (dijkstra != null && aStar != null) {
            action.accept(dijkstra.player());
            action.accept(aStar.player());
        }
    }
    private void tick(){
        if (dijkstra == null || aStar == null
                || (!dijkstra.player().isPlaying() && !aStar.player().isPlaying())) {
            return;
        }
        int perTick=(int) Math.round(speed.getValue());
        dijkstra.player().setEventsPerTick(perTick);
        aStar.player().setEventsPerTick(perTick);
        dijkstra.player().tick();
        aStar.player().tick();
        refresh();
    }
    private void refresh(){
        if (dijkstra != null && aStar != null) {
            leftLayer.setPosition(dijkstra.player().position());
            rightLayer.setPosition(aStar.player().position());
            leftCounter.setText(counter("Dijkstra", dijkstra));
            rightCounter.setText(counter("A*", aStar));
        }
        left.redraw();
        right.redraw();
    }
    private static String counter(String name, Side side){
        return String.format(Locale.ROOT, "%s: %d of %d nodes visited   run time %.2f ms   route %s",
                name, side.recorder().visitedUpTo(side.player().position()), side.recorder().visitedNodes(),
                side.millis(), minutes(side.route().totalSeconds()));
    }

    private static String minutes(double seconds) {
        if (seconds == Double.POSITIVE_INFINITY) {
            return "no route";
        }
        long s = Math.round(seconds);
        return (s / 60) + " min " + (s % 60) + " s";
    }
}
