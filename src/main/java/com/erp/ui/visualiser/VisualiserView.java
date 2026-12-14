package com.erp.ui.visualiser;
import com.erp.algo.AStar;
import com.erp.algo.Alt;
import com.erp.algo.Dijkstra;
import com.erp.api.TileLoader;
import com.erp.ui.Background;
import com.erp.core.GraphOverlay;
import com.erp.core.PathFinder;
import com.erp.core.RoadGraph;
import com.erp.core.Route;
import com.erp.core.SearchObserver;
import com.erp.ui.Cards;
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
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Duration;


public final class VisualiserView extends BorderPane{
    private final MercatorViewport viewport = new MercatorViewport();
    private final MapView left = new MapView(viewport);
    private final MapView right = new MapView(viewport);
    private final TileLayer leftTiles;
    private final TileLayer rightTiles;
    private final Label leftCounter = new Label("Dijkstra");
    private final Label rightCounter = new Label("A*");
    private final Label rightTitle = Cards.title("A*");
    private final Label rightDescription = Cards.caption("");
    private final ComboBox<String> rightChoice = new ComboBox<>();
    private final Label hint = new Label("Load an area first.");
    private final Slider speed = new Slider(1, 400, 40);

    private RoadGraph graph;
    private GraphOverlay overlay=GraphOverlay.EMPTY;
    private ExploredLayer leftLayer;
    private ExploredLayer rightLayer;
    private LandmarkLayer landmarkLayer;
    private Alt alt;
    private Side dijkstra;
    private Side second;
    private int start=-1;
    private int goal=-1;
    /** Bumped whenever a running search becomes stale; results from older searches are dropped. */
    private int searchId;

    private record Side(SearchRecorder recorder, PlaybackController player, Route route, double millis){

    }
    public VisualiserView(TileLoader tiles, Consumer<String> onError){
        this.leftTiles = new TileLayer(tiles, left::requestRedraw, onError);
        this.rightTiles = new TileLayer(tiles, right::requestRedraw, onError);
        left.setOnViewChanged(right::requestRedraw);
        right.setOnViewChanged(left::requestRedraw);
        left.setOnMapClicked(this::clicked);
        right.setOnMapClicked(this::clicked);
        VBox leftBox = mapCard(Cards.title("Dijkstra"), Cards.caption("Spreads in every direction"), left, leftCounter);
        VBox rightBox = mapCard(rightTitle, rightDescription, right, rightCounter);
        rightChoice.getItems().setAll(A_STAR, ALT);
        rightChoice.setValue(A_STAR);
        rightChoice.setMaxWidth(Region.USE_PREF_SIZE);
        rightChoice.setOnAction(e -> rightAlgorithmChanged());
        describeRightSide();
        HBox maps = new HBox(12, leftBox, rightBox);
        maps.setPadding(new Insets(12));
        setCenter(maps);
        Button play = Cards.primary(new Button("Play"));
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
        hint.getStyleClass().add("caption");
        speed.setPrefWidth(160);
        HBox controls = new HBox(10, play, pause, step, reset, Cards.caption("Speed"), speed,
                Cards.caption("Compare with"), rightChoice, hint);
        controls.setAlignment(Pos.CENTER_LEFT);
        controls.getChildren().stream().filter(node -> node != hint && node instanceof Region)
                .forEach(node -> ((Region) node).setMinWidth(Region.USE_PREF_SIZE));
        HBox legend = new HBox(18,
                legendItem("legend-dot", "#1ea03c", "Start"), legendItem("legend-dot", "#d71e1e", "Goal"),
                legendItem("legend-line", "linear-gradient(to right, #1a1ae6, #1ae6e6, #1ae61a, #e6e61a, #e61a1a)",
                        "Explored, early to late"),
                legendItem("legend-dot", "#ffeb00", "Frontier"), legendItem("legend-line", "black", "Route"),
                legendItem("legend-dot", "#8e24aa", "Landmark"));
        legend.setAlignment(Pos.CENTER_LEFT);
        VBox bottom = new VBox(8, controls, legend);
        bottom.getStyleClass().add("toolbar-bar");
        setBottom(bottom);
        Timeline timer = new Timeline(new KeyFrame(Duration.millis(33), e -> tick()));
        timer.setCycleCount(Animation.INDEFINITE);
        timer.play();
    }
    private static final String A_STAR = "A*";
    private static final String ALT = "ALT (A*, landmarks)";

    private static VBox mapCard(Label title, Label description, MapView map, Label counter) {
        HBox header = new HBox(8, title, description);
        header.setAlignment(Pos.BASELINE_LEFT);
        counter.getStyleClass().add("counter");
        VBox box = new VBox(header, map, counter);
        box.getStyleClass().add("map-card");
        VBox.setVgrow(map, Priority.ALWAYS);
        HBox.setHgrow(box, Priority.ALWAYS);
        return box;
    }

    private static HBox legendItem(String shape, String colour, String text) {
        Region swatch = new Region();
        swatch.getStyleClass().add(shape);
        swatch.setStyle("-fx-background-color: " + colour + ";");
        HBox item = new HBox(5, swatch, Cards.caption(text));
        item.setAlignment(Pos.CENTER_LEFT);
        return item;
    }

    public void setArea(RoadGraph graph, GraphOverlay overlay, double minLat, double minLon,
                        double maxLat, double maxLon) {
        this.graph = graph;
        this.overlay = overlay;
        this.start = -1;
        this.goal = -1;
        this.searchId++;
        this.dijkstra = null;
        this.second = null;
        leftLayer = new ExploredLayer(graph);
        rightLayer = new ExploredLayer(graph);
        // Tiles and roads only change with the view; the search animation lives on the overlay.
        left.setLayers(List.of(leftTiles, new RoadLayer(graph)), List.of(leftLayer, new AttributionLayer()));
        alt = Alt.forGraph(graph);
        landmarkLayer = new LandmarkLayer(graph);
        right.setLayers(List.of(rightTiles, new RoadLayer(graph)),
                List.of(rightLayer, landmarkLayer, new AttributionLayer()));
        describeRightSide();
        viewport.fit(minLat, minLon, maxLat, maxLon);
        leftCounter.setText("Dijkstra");
        rightCounter.setText(rightName());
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
            searchId++;
            dijkstra = null;
            second = null;
            leftLayer.setSearch(null, null);
            rightLayer.setSearch(null, null);
            hint.setText("Now click the goal.");
        }
        else{
            goal=node;
            startSearch();
        }
        leftLayer.setEndpoints(start, goal);
        rightLayer.setEndpoints(start, goal);
        refresh();
    }
    private boolean altChosen() {
        return ALT.equals(rightChoice.getValue());
    }

    private String rightName() {
        return altChosen() ? "ALT" : "A*";
    }

    private PathFinder rightFinder() {
        return altChosen() && alt != null ? alt : new AStar();
    }

    private void describeRightSide() {
        rightTitle.setText(rightName());
        rightDescription.setText(altChosen()
                ? "A* guided by travel times to and from " + Alt.DEFAULT_LANDMARKS + " landmarks"
                : "Heads towards the goal");
        if (landmarkLayer != null) {
            if (altChosen()) {
                landmarkLayer.show(alt.landmarks().nodes());
            } else {
                landmarkLayer.clear();
            }
        }
    }

    private void rightAlgorithmChanged() {
        describeRightSide();
        if (graph != null && start >= 0 && goal >= 0) {
            startSearch();
        } else {
            rightCounter.setText(rightName());
        }
        refresh();
    }

    /** Runs both searches on the background thread so the UI stays responsive. */
    private void startSearch() {
        RoadGraph g = graph;
        GraphOverlay o = overlay;
        int s = start;
        int t = goal;
        PathFinder rightFinder = rightFinder();
        int id = ++searchId;
        dijkstra = null;
        second = null;
        leftLayer.setSearch(null, null);
        rightLayer.setSearch(null, null);
        hint.setText("Searching…");
        Background.run(
                () -> new Side[]{run(new Dijkstra(), g, o, s, t), run(rightFinder, g, o, s, t)},
                sides -> {
                    if (id != searchId) {
                        return; // superseded by a newer click, algorithm switch or area
                    }
                    dijkstra = sides[0];
                    second = sides[1];
                    leftLayer.setSearch(dijkstra.recorder(), dijkstra.route());
                    rightLayer.setSearch(second.recorder(), second.route());
                    forBoth(PlaybackController::play);
                    hint.setText("Playing. Click again to choose a new start.");
                    refresh();
                },
                message -> {
                    if (id == searchId) {
                        hint.setText("Search failed: " + message);
                    }
                });
    }

    private static Side run(PathFinder finder, RoadGraph graph, GraphOverlay overlay, int start, int goal){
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
        if (dijkstra != null && second != null) {
            action.accept(dijkstra.player());
            action.accept(second.player());
        }
    }
    private void tick(){
        if (dijkstra == null || second == null
                || (!dijkstra.player().isPlaying() && !second.player().isPlaying())) {
            return;
        }
        int perTick=(int) Math.round(speed.getValue());
        dijkstra.player().setEventsPerTick(perTick);
        second.player().setEventsPerTick(perTick);
        dijkstra.player().tick();
        second.player().tick();
        refresh();
    }
    private void refresh(){
        if (dijkstra != null && second != null) {
            leftLayer.setPosition(dijkstra.player().position());
            rightLayer.setPosition(second.player().position());
            leftCounter.setText(counter("Dijkstra", dijkstra));
            rightCounter.setText(counter(rightName(), second));
        }
        left.redrawOverlay();
        right.redrawOverlay();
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
