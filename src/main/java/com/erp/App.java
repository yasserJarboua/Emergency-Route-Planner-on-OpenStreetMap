package com.erp;

import com.erp.algo.Dijkstra;
import com.erp.api.AreaDownloadService;
import com.erp.api.DiskCache;
import com.erp.api.NominatimClient;
import com.erp.api.OverpassClient;
import com.erp.api.RateLimitedHttpClient;
import com.erp.api.TileLoader;
import com.erp.core.Area;
import com.erp.core.Edge;
import com.erp.core.GraphOverlay;
import com.erp.core.HttpFetcher;
import com.erp.core.PathFinder;
import com.erp.core.RoadGraph;
import com.erp.core.Route;
import com.erp.core.ScenarioDao;
import com.erp.core.SearchObserver;
import com.erp.core.Station;
import com.erp.coverage.ReachableArea;
import com.erp.coverage.StationPlacement;
import com.erp.db.Database;
import com.erp.db.JdbcAreaDao;
import com.erp.db.JdbcIncidentDao;
import com.erp.db.JdbcPoiDao;
import com.erp.db.JdbcScenarioDao;
import com.erp.db.ReportQueries;
import com.erp.dispatch.AmbulanceFleet;
import com.erp.dispatch.DispatchDecision;
import com.erp.dispatch.DispatchEngine;
import com.erp.dispatch.DispatchService;
import com.erp.dispatch.SimulatedClock;
import com.erp.osm.PoiExtractor;
import com.erp.overlay.Scenario;
import com.erp.overlay.ScenarioOverlay;
import com.erp.ui.dispatch.AmbulanceLayer;
import com.erp.ui.dispatch.DispatchPanel;
import com.erp.ui.dispatch.PoiLayer;
import com.erp.ui.dispatch.RouteLayer;
import com.erp.ui.live.ClosureTool;
import com.erp.ui.live.CoverageLayer;
import com.erp.ui.live.OfflineBanner;
import com.erp.ui.live.RouteCompareLayer;
import com.erp.ui.live.RushHourTool;
import com.erp.ui.map.AreaChooserScreen;
import com.erp.ui.map.AttributionLayer;
import com.erp.ui.map.MapView;
import com.erp.ui.map.RoadLayer;
import com.erp.ui.map.TileLayer;
import com.erp.ui.visualiser.VisualiserView;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.StringConverter;

public final class App extends Application {
    private static final Instant SIMULATION_START = Instant.parse("2026-01-01T08:00:00Z");
    private static final int AMBULANCES_PER_STATION = 2;
    private static final Duration TIME_ON_SCENE = Duration.ofMinutes(10);
    private static final double RUSH_HOUR_RADIUS_METERS = 500;
    private static final double RUSH_HOUR_SPEED_FACTOR = 0.4;
    private static final DateTimeFormatter SCENARIO_TIME =
            DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneOffset.UTC);

    private final Path dataDirectory;
    private final HttpFetcher suppliedHttp;
    private Database database;
    private MapView map;
    private TileLayer tiles;
    private VisualiserView visualiser;
    private OfflineBanner banner;
    private NominatimClient nominatim;
    private VBox areaTools;
    private long currentAreaId = -1;

    public App() {
        this(Path.of(System.getProperty("erp.dataDir",
                Path.of(System.getProperty("user.home"), ".emergency-route-planner").toString())), null);
    }

    App(Path dataDirectory, HttpFetcher http) {
        this.dataDirectory = dataDirectory;
        this.suppliedHttp = http;
    }

    public static void main(String[] args) {
        launch(args);
    }

    @Override
    public void start(Stage stage) {
        database = new Database(dataDirectory.resolve("erp.db"));
        HttpFetcher http = suppliedHttp != null ? suppliedHttp
                : new RateLimitedHttpClient(RateLimitedHttpClient.DEFAULT_USER_AGENT,
                        new DiskCache(dataDirectory.resolve("cache")));
        TileLoader loader = new TileLoader(http, TileLoader.DEFAULT_TEMPLATE);
        nominatim = new NominatimClient(http, NominatimClient.DEFAULT_ENDPOINT);
        AreaDownloadService service = new AreaDownloadService(
                new OverpassClient(http, OverpassClient.DEFAULT_ENDPOINT),
                new JdbcAreaDao(database), new JdbcPoiDao(database));
        banner = new OfflineBanner();
        map = new MapView();
        map.setId("city-map");
        tiles = new TileLayer(loader, map::redraw, banner::show);
        map.setLayers(List.of(tiles, new AttributionLayer()));
        visualiser = new VisualiserView(loader, banner::show);
        AreaChooserScreen chooser = new AreaChooserScreen(service, map, this::areaLoaded, banner::show);
        chooser.setPrefWidth(360);

        areaTools = new VBox(8);
        areaTools.setPadding(new Insets(0, 10, 10, 10));
        ScrollPane side = new ScrollPane(new VBox(8, chooser, new Separator(), areaTools));
        side.setFitToWidth(true);
        side.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        side.setPrefWidth(390);

        BorderPane city = new BorderPane();
        city.setCenter(map);
        city.setRight(side);
        Tab cityTab = new Tab("City map", city);
        cityTab.setClosable(false);
        Tab algorithmTab = new Tab("Algorithm visualiser", visualiser);
        algorithmTab.setClosable(false);
        TextArea reportText = new TextArea();
        Tab reportTab = new Tab("Reports", reportsPane(reportText));
        reportTab.setClosable(false);
        reportTab.setOnSelectionChanged(e -> {
            if (reportTab.isSelected()) {
                reportText.setText(reportsText());
            }
        });
        BorderPane root = new BorderPane();
        root.setTop(banner);
        root.setCenter(new TabPane(cityTab, algorithmTab, reportTab));
        Scene scene = new Scene(root, 1300, 820);
        if (App.class.getResource("/ui/styles.css") != null) {
            scene.getStylesheets().add(App.class.getResource("/ui/styles.css").toExternalForm());
        }
        stage.setTitle("Emergency Route Planner");
        stage.setScene(scene);
        stage.show();
        if (!chooser.savedAreas().isEmpty()) {
            chooser.load(chooser.savedAreas().get(0));
        }
    }

    private void areaLoaded(AreaDownloadService.LoadedArea loaded) {
        if (database == null) return;
        Area area = loaded.area();
        RoadGraph graph = loaded.graph();
        currentAreaId = area.id();
        map.viewport().fit(area.minLat(), area.minLon(), area.maxLat(), area.maxLon());

        SimulatedClock clock = new SimulatedClock(SIMULATION_START);
        AmbulanceFleet fleet = new AmbulanceFleet(clock,
                AmbulanceFleet.ambulancesAt(loaded.stations(), AMBULANCES_PER_STATION));
        ScenarioOverlay overlay = new ScenarioOverlay();
        DispatchEngine engine = new DispatchEngine(graph, overlay, fleet, loaded.hospitals(), TIME_ON_SCENE);
        DispatchService dispatch = new DispatchService(engine, new JdbcIncidentDao(database), clock, area.id());
        RouteLayer routes = new RouteLayer(graph);
        RouteCompareLayer compare = new RouteCompareLayer(graph);
        CoverageLayer coverage = new CoverageLayer(graph);
        DispatchPanel panel = new DispatchPanel(graph, dispatch, clock, routes, map::redraw);
        panel.enableAddressSearch(nominatim,
                new NominatimClient.Bounds(area.minLat(), area.minLon(), area.maxLat(), area.maxLon()));
        panel.setDistrictResolver((lat, lon) -> PoiExtractor.districtOf(loaded.places(), lat, lon, "Unknown"));

        map.setLayers(List.of(tiles, new RoadLayer(graph), coverage, compare, routes,
                new PoiLayer(loaded.stations(), loaded.hospitals()), new AmbulanceLayer(graph, fleet),
                new AttributionLayer()));

        Label toolStatus = new Label();
        toolStatus.setId("tool-status");
        toolStatus.setWrapText(true);

        ToggleGroup mode = new ToggleGroup();
        RadioButton report = new RadioButton("Click = report an incident");
        RadioButton close = new RadioButton("Click = close / reopen a street");
        RadioButton rush = new RadioButton("Click = rush hour (500 m, 40 % speed)");
        report.setId("mode-report");
        close.setId("mode-close");
        rush.setId("mode-rush");
        for (RadioButton button : List.of(report, close, rush)) {
            button.setToggleGroup(mode);
        }
        report.setSelected(true);

        int[] stationNodes = loaded.stations().stream().mapToInt(Station::nodeId).toArray();
        boolean[] coverageShown = {false};
        DispatchDecision[] last = new DispatchDecision[1];

        Supplier<ReachableArea> refreshCoverage = () -> {
            ReachableArea reachable = new ReachableArea(graph, overlay, stationNodes, ReachableArea.EIGHT_MINUTES);
            coverage.show(reachable, stationNodes);
            coverageShown[0] = true;
            return reachable;
        };
        Consumer<String> afterOverlayChanged = message -> {
            String text = message;
            if (last[0] != null) {
                text = text + "\n" + showRecomputedRoutes(graph, overlay, last[0], routes, compare);
            }
            if (coverageShown[0]) {
                refreshCoverage.get();
            }
            toolStatus.setText(text);
            map.redraw();
        };

        map.setOnMapClicked((lat, lon) -> {
            if (report.isSelected()) {
                compare.clear();
                last[0] = panel.dispatchAt(lat, lon).orElse(null);
                toolStatus.setText("");
                return;
            }
            if (close.isSelected()) {
                Edge edge = ClosureTool.toggle(graph, overlay, lat, lon);
                if (edge == null) {
                    return;
                }
                afterOverlayChanged.accept((overlay.isClosed(edge) ? "Closed " : "Reopened ") + streetName(edge) + ".");
            } else {
                int slowed = RushHourTool.apply(graph, overlay, lat, lon,
                        RUSH_HOUR_RADIUS_METERS, RUSH_HOUR_SPEED_FACTOR);
                afterOverlayChanged.accept("Rush hour: " + slowed + " road segments slowed down.");
            }
        });

        Button coverageButton = new Button("Show 8-minute coverage");
        coverageButton.setOnAction(e -> {
            ReachableArea reachable = refreshCoverage.get();
            double total = ReachableArea.totalMeters(graph);
            double share = total == 0 ? 0 : 100 * reachable.coveredMeters() / total;
            toolStatus.setText(String.format(Locale.ROOT,
                    "%.0f %% of the road network is reached within 8 minutes.", share));
            map.redraw();
        });

        Button suggest = new Button("Where should the next station go?");
        suggest.setOnAction(e -> {
            StationPlacement.Result best = StationPlacement.best(graph, overlay, stationNodes,
                    StationPlacement.gridCandidates(graph, 6, 6), ReachableArea.EIGHT_MINUTES);
            refreshCoverage.get();
            coverage.showSuggestion(best.node());
            toolStatus.setText(String.format(Locale.ROOT,
                    "A station at the yellow marker would add %.1f km of road segments reached within 8 minutes.",
                    best.gainedMeters() / 1000));
            map.redraw();
        });

        Button clear = new Button("Clear closures and slowdowns");
        clear.setOnAction(e -> {
            overlay.clear();
            compare.clear();
            if (last[0] != null) {
                routes.show(last[0]);
            }
            if (coverageShown[0]) {
                refreshCoverage.get();
            }
            toolStatus.setText("All streets are open at normal speed.");
            map.redraw();
        });

        ScenarioDao scenarios = new JdbcScenarioDao(database);
        ComboBox<Scenario> savedScenarios = new ComboBox<>();
        savedScenarios.setPromptText("Load a saved scenario");
        savedScenarios.setConverter(new StringConverter<>() {
            @Override
            public String toString(Scenario scenario) {
                return scenario == null ? "" : scenario.name();
            }

            @Override
            public Scenario fromString(String text) {
                return null;
            }
        });
        savedScenarios.getItems().setAll(scenarios.findByArea(area.id()));
        savedScenarios.setOnAction(e -> {
            Scenario chosen = savedScenarios.getValue();
            if (chosen == null) {
                return;
            }
            overlay.load(chosen);
            afterOverlayChanged.accept("Loaded " + chosen.name() + ": " + chosen.closedEdgeIds().size()
                    + " closed and " + chosen.speedFactors().size() + " slowed road segments.");
        });

        Button save = new Button("Save closures and slowdowns as a scenario");
        save.setOnAction(e -> {
            if (overlay.isEmpty()) {
                toolStatus.setText("Nothing to save: no street is closed or slowed down.");
                return;
            }
            String name = "Scenario " + SCENARIO_TIME.format(clock.now());
            scenarios.save(overlay.toScenario(area.id(), name));
            savedScenarios.getItems().setAll(scenarios.findByArea(area.id()));
            toolStatus.setText("Saved " + name + ".");
        });

        areaTools.getChildren().setAll(
                new Label("What a click on the map does:"), report, close, rush,
                coverageButton, suggest, clear, save, savedScenarios, toolStatus,
                new Separator(), panel);

        visualiser.setArea(graph, overlay, area.minLat(), area.minLon(), area.maxLat(), area.maxLon());
        banner.hide();
    }

    private static String showRecomputedRoutes(RoadGraph graph, GraphOverlay overlay, DispatchDecision decision,
                                               RouteLayer routes, RouteCompareLayer compare) {
        PathFinder dijkstra = new Dijkstra();
        int patient = decision.incident().nodeId();
        Route toPatient = dijkstra.find(graph, overlay, decision.ambulance().nodeId(), patient, SearchObserver.NONE);
        Route toHospital = decision.hasHospital()
                ? dijkstra.find(graph, overlay, patient, decision.hospital().nodeId(), SearchObserver.NONE)
                : null;
        routes.showIncident(decision.incident().lat(), decision.incident().lon());
        compare.showOld(Arrays.asList(decision.toPatient(), decision.toHospital()));
        compare.showNew(Arrays.asList(toPatient, toHospital));
        if (!toPatient.found()) {
            return "The ambulance can no longer reach the patient.";
        }
        return "New ETA to the patient: " + DispatchPanel.minutes(toPatient.totalSeconds())
                + " (was " + DispatchPanel.minutes(decision.responseSeconds()) + ").";
    }

    private static String streetName(Edge edge) {
        return edge.streetName() == null || edge.streetName().isBlank() ? "an unnamed road" : edge.streetName();
    }

    private Node reportsPane(TextArea text) {
        text.setId("report-text");
        text.setEditable(false);
        text.setStyle("-fx-font-family: monospace;");
        text.setText("Load an area first.");
        Button refresh = new Button("Refresh");
        refresh.setOnAction(e -> text.setText(reportsText()));
        VBox box = new VBox(8, refresh, text);
        VBox.setVgrow(text, Priority.ALWAYS);
        box.setPadding(new Insets(8));
        return box;
    }

    private String reportsText() {
        if (database == null || currentAreaId < 0) {
            return "Load an area first.";
        }
        ReportQueries reports = new ReportQueries(database);
        StringBuilder text = new StringBuilder("Average response time per district\n");
        for (ReportQueries.DistrictAverage row : reports.averageResponseByDistrict(currentAreaId)) {
            text.append(String.format(Locale.ROOT, "%-30s %4d dispatches %7.1f min%n",
                    row.district(), row.dispatches(), row.averageSeconds() / 60));
        }
        text.append("\nAverage response time per hour (simulated clock, UTC)\n");
        for (ReportQueries.HourAverage row : reports.averageResponseByHour(currentAreaId)) {
            text.append(String.format(Locale.ROOT, "%02d:00 %4d dispatches %7.1f min%n",
                    row.hour(), row.dispatches(), row.averageSeconds() / 60));
        }
        return text.toString();
    }

    @Override
    public void stop() {
        if (database != null) {
            database.close();
            database = null;
        }
    }
}
