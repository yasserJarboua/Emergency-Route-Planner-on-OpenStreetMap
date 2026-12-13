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
import com.erp.ui.Cards;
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
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.util.StringConverter;

public final class App extends Application {
    private static final Instant SIMULATION_START = Instant.parse("2026-01-01T08:00:00Z");
    private static final int AMBULANCES_PER_STATION = 2;
    private static final Duration TIME_ON_SCENE = Duration.ofMinutes(10);
    private static final double RUSH_HOUR_RADIUS_METERS = 500;
    private static final double RUSH_HOUR_SPEED_FACTOR = 0.4;
    private static final double MAX_BAR_WIDTH = 70;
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
    private VBox dispatchColumn;
    private Label areaChip;
    private VBox legend;
    private Runnable fitArea = () -> {};
    private final TextArea reportText = new TextArea();
    private final Label dispatchCount = new Label("-");
    private final Label averageResponse = new Label("-");
    private final Label districtCount = new Label("-");
    private BarChart<String, Number> districtChart;
    private BarChart<String, Number> hourChart;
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
        database = Database.open(dataDirectory.resolve("erp.db"));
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

        areaTools = new VBox(12, Cards.card("Map tools",
                Cards.placeholder("Load an area to report incidents, close streets and plan coverage.")));
        VBox leftContent = new VBox(chooser, areaTools);
        leftContent.getStyleClass().add("sidebar-content");
        dispatchColumn = new VBox(12, Cards.card("Dispatch",
                Cards.placeholder("Load an area to dispatch ambulances.")));
        dispatchColumn.getStyleClass().add("sidebar-content");

        legend = legend();
        legend.setVisible(false);
        StackPane mapFrame = new StackPane(map, mapControls(), legend);
        mapFrame.getStyleClass().add("map-frame");

        BorderPane city = new BorderPane();
        city.setLeft(sidebar(leftContent, 340, false));
        city.setCenter(mapFrame);
        city.setRight(sidebar(dispatchColumn, 360, true));
        Tab cityTab = new Tab("City map", city);
        cityTab.setClosable(false);
        Tab algorithmTab = new Tab("Algorithm visualiser", visualiser);
        algorithmTab.setClosable(false);
        Tab reportTab = new Tab("Reports", reportsPane());
        reportTab.setClosable(false);
        reportTab.setOnSelectionChanged(e -> {
            if (reportTab.isSelected()) {
                refreshReports();
            }
        });
        BorderPane root = new BorderPane();
        root.setTop(new VBox(header(), banner));
        root.setCenter(new TabPane(cityTab, algorithmTab, reportTab));
        Rectangle2D screen = Screen.getPrimary().getVisualBounds();
        Scene scene = new Scene(root, Math.min(1360, screen.getWidth() - 20), Math.min(840, screen.getHeight() - 50));
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.Q, KeyCombination.SHORTCUT_DOWN), Platform::exit);
        if (App.class.getResource("/ui/styles.css") != null) {
            scene.getStylesheets().add(App.class.getResource("/ui/styles.css").toExternalForm());
        }
        stage.setTitle("Emergency Route Planner");
        stage.setScene(scene);
        stage.show();
        stage.setX(screen.getMinX() + Math.max(0, (screen.getWidth() - stage.getWidth()) / 2));
        stage.setY(screen.getMinY() + Math.max(0, (screen.getHeight() - stage.getHeight()) / 2));
        if (!chooser.savedAreas().isEmpty()) {
            chooser.load(chooser.savedAreas().get(0));
        }
    }

    private void areaLoaded(AreaDownloadService.LoadedArea loaded) {
        if (database == null) return;
        Area area = loaded.area();
        RoadGraph graph = loaded.graph();
        currentAreaId = area.id();
        fitArea = () -> {
            map.viewport().fit(area.minLat(), area.minLon(), area.maxLat(), area.maxLon());
            map.redraw();
        };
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

        Label toolStatus = Cards.status(new Label());
        toolStatus.setId("tool-status");

        ToggleGroup mode = new ToggleGroup();
        RadioButton report = new RadioButton("Report an incident");
        RadioButton close = new RadioButton("Close or reopen a street");
        RadioButton rush = new RadioButton("Rush hour (500 m around, 40 % speed)");
        report.setId("mode-report");
        close.setId("mode-close");
        rush.setId("mode-rush");
        for (RadioButton button : List.of(report, close, rush)) {
            button.setToggleGroup(mode);
            button.getStyleClass().add("mode-option");
            button.setMaxWidth(Double.MAX_VALUE);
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
        clear.getStyleClass().add("danger");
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

        savedScenarios.setMaxWidth(Double.MAX_VALUE);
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
                Cards.card("Map click", Cards.caption("Choose what happens when you click the map."),
                        report, close, rush, toolStatus),
                Cards.card("Coverage and stations",
                        Cards.caption("Roads reached within 8 minutes, one colour per station."),
                        coverageButton, suggest),
                Cards.card("Scenarios", Cards.caption("Save the current closures and slowdowns, or load saved ones."),
                        save, savedScenarios, clear));
        VBox.setVgrow(panel, Priority.ALWAYS);
        dispatchColumn.getChildren().setAll(panel);
        int ambulances = loaded.stations().size() * AMBULANCES_PER_STATION;
        areaChip.setText(area.name() + "   |   " + loaded.stations().size() + " stations   |   "
                + loaded.hospitals().size() + " hospitals   |   " + ambulances + " ambulances");
        legend.setVisible(true);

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

    private Node reportsPane() {
        reportText.setId("report-text");
        reportText.setEditable(false);
        reportText.getStyleClass().add("report-text");
        reportText.setPrefRowCount(8);
        reportText.setText("Load an area first.");
        Button refresh = Cards.primary(new Button("Refresh"));
        refresh.setMaxWidth(Region.USE_PREF_SIZE);
        refresh.setOnAction(e -> refreshReports());
        Label title = new Label("Response-time reports");
        title.getStyleClass().add("page-title");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox top = new HBox(12, new VBox(2, title,
                Cards.caption("Time from the call until the ambulance reaches the patient, on the simulated clock (UTC).")),
                spacer, refresh);
        top.setAlignment(Pos.CENTER_LEFT);

        HBox tiles = new HBox(12, tile("Dispatches", dispatchCount), tile("Average response", averageResponse),
                tile("Districts with incidents", districtCount));
        districtChart = barChart();
        hourChart = barChart();
        HBox charts = new HBox(12, chartCard("Average response per district", districtChart),
                chartCard("Average response per hour", hourChart));
        VBox details = Cards.card("Details", reportText);
        VBox page = new VBox(12, top, tiles, charts, details);
        VBox.setVgrow(charts, Priority.ALWAYS);
        page.setPadding(new Insets(16));
        return page;
    }

    private static VBox tile(String name, Label value) {
        value.getStyleClass().add("tile-value");
        VBox tile = new VBox(Cards.caption(name), value);
        tile.getStyleClass().add("tile");
        HBox.setHgrow(tile, Priority.ALWAYS);
        tile.setMaxWidth(Double.MAX_VALUE);
        return tile;
    }

    private static BarChart<String, Number> barChart() {
        NumberAxis minutes = new NumberAxis();
        minutes.setLabel("minutes");
        minutes.setTickLabelFormatter(new StringConverter<>() {
            @Override
            public String toString(Number value) {
                return String.format(Locale.ROOT, "%.1f", value.doubleValue());
            }

            @Override
            public Number fromString(String text) {
                return Double.parseDouble(text);
            }
        });
        BarChart<String, Number> chart = new BarChart<>(new CategoryAxis(), minutes);
        chart.setAnimated(false);
        chart.setLegendVisible(false);
        chart.setMinHeight(200);
        chart.setPrefHeight(260);
        chart.setBarGap(0);
        chart.widthProperty().addListener((property, before, after) -> fitBars(chart));
        return chart;
    }

    private static void fitBars(BarChart<String, Number> chart) {
        int categories = chart.getData().isEmpty() ? 1 : Math.max(1, chart.getData().get(0).getData().size());
        double plotWidth = Math.max(0, chart.getWidth() - 90);
        chart.setCategoryGap(Math.max(10, plotWidth / categories - MAX_BAR_WIDTH));
    }

    private static VBox chartCard(String title, BarChart<String, Number> chart) {
        VBox card = Cards.card(title, chart);
        VBox.setVgrow(chart, Priority.ALWAYS);
        HBox.setHgrow(card, Priority.ALWAYS);
        card.setMaxWidth(Double.MAX_VALUE);
        card.setPrefWidth(400);
        return card;
    }

    private void refreshReports() {
        reportText.setText(reportsText());
        districtChart.getData().clear();
        hourChart.getData().clear();
        if (database == null || currentAreaId < 0) {
            dispatchCount.setText("-");
            averageResponse.setText("-");
            districtCount.setText("-");
            return;
        }
        ReportQueries reports = new ReportQueries(database);
        List<ReportQueries.DistrictAverage> districts = reports.averageResponseByDistrict(currentAreaId);
        XYChart.Series<String, Number> perDistrict = new XYChart.Series<>();
        int total = 0;
        double totalSeconds = 0;
        for (ReportQueries.DistrictAverage row : districts) {
            perDistrict.getData().add(new XYChart.Data<>(row.district(), row.averageSeconds() / 60));
            total += row.dispatches();
            totalSeconds += row.averageSeconds() * row.dispatches();
        }
        XYChart.Series<String, Number> perHour = new XYChart.Series<>();
        for (ReportQueries.HourAverage row : reports.averageResponseByHour(currentAreaId)) {
            perHour.getData().add(new XYChart.Data<>(String.format(Locale.ROOT, "%02d:00", row.hour()),
                    row.averageSeconds() / 60));
        }
        districtChart.getData().add(perDistrict);
        hourChart.getData().add(perHour);
        fitBars(districtChart);
        fitBars(hourChart);
        dispatchCount.setText(String.valueOf(total));
        averageResponse.setText(total == 0 ? "-" : DispatchPanel.minutes(totalSeconds / total));
        districtCount.setText(String.valueOf(districts.size()));
    }

    private HBox header() {
        StackPane logo = new StackPane(logoBar(20, 6), logoBar(6, 20));
        logo.getStyleClass().add("app-logo");
        Label title = new Label("Emergency Route Planner");
        title.getStyleClass().add("app-title");
        Label subtitle = new Label("Ambulance dispatch on OpenStreetMap");
        subtitle.getStyleClass().add("app-subtitle");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        areaChip = new Label("No area loaded");
        areaChip.getStyleClass().add("chip");
        Button close = new Button("Close");
        close.getStyleClass().add("header-button");
        close.setTooltip(new Tooltip("Close the application (Ctrl+Q)"));
        close.setOnAction(e -> Platform.exit());
        HBox header = new HBox(logo, new VBox(title, subtitle), spacer, areaChip, close);
        header.getStyleClass().add("app-header");
        return header;
    }

    private static Region logoBar(double width, double height) {
        Region bar = new Region();
        bar.getStyleClass().add("app-logo-bar");
        bar.setMinSize(width, height);
        bar.setMaxSize(width, height);
        return bar;
    }

    private static ScrollPane sidebar(VBox content, double width, boolean fillHeight) {
        ScrollPane side = new ScrollPane(content);
        side.getStyleClass().add("sidebar");
        side.setFitToWidth(true);
        side.setFitToHeight(fillHeight);
        side.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        side.setPrefWidth(width);
        side.setMinWidth(width);
        return side;
    }

    private Node mapControls() {
        Button zoomIn = new Button("+");
        zoomIn.setTooltip(new Tooltip("Zoom in"));
        zoomIn.setOnAction(e -> zoom(1));
        Button zoomOut = new Button("\u2212");
        zoomOut.setTooltip(new Tooltip("Zoom out"));
        zoomOut.setOnAction(e -> zoom(-1));
        Button fit = new Button("Fit");
        fit.getStyleClass().add("fit");
        fit.setTooltip(new Tooltip("Show the whole area"));
        fit.setOnAction(e -> fitArea.run());
        VBox controls = new VBox(zoomIn, zoomOut, fit);
        controls.getStyleClass().add("map-controls");
        controls.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        controls.setPickOnBounds(false);
        StackPane.setAlignment(controls, Pos.TOP_LEFT);
        StackPane.setMargin(controls, new Insets(12));
        return controls;
    }

    private void zoom(int levels) {
        map.viewport().zoomAt(map.getWidth() / 2, map.getHeight() / 2, levels);
        map.redraw();
    }

    private static VBox legend() {
        Label title = new Label("Legend");
        title.getStyleClass().add("legend-title");
        VBox box = new VBox(title,
                legendRow(marker("S", "#1e5ac8", "white"), "Ambulance station"),
                legendRow(marker("H", "white", "#c81e1e"), "Hospital"),
                legendRow(swatch("legend-marker", "-fx-background-color: #2e7d32; -fx-border-color: white;"),
                        "Free ambulance"),
                legendRow(swatch("legend-marker", "-fx-background-color: #9e9e9e; -fx-border-color: white;"),
                        "Busy ambulance"),
                legendRow(marker("X", "transparent", "#d50000"), "Incident"),
                legendRow(line("#ef6c00", false), "Route to the patient"),
                legendRow(line("#6a1b9a", true), "Route to the hospital"),
                legendRow(line("#3c3c3c", true), "Route before a closure"),
                legendRow(line("#145adc", false), "Route after a closure"),
                legendRow(swatch("legend-dot", "-fx-background-color: #ffd600; -fx-border-color: black;"),
                        "Suggested station"));
        box.getStyleClass().add("legend");
        box.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        box.setMouseTransparent(true);
        StackPane.setAlignment(box, Pos.BOTTOM_LEFT);
        StackPane.setMargin(box, new Insets(12));
        return box;
    }

    private static HBox legendRow(Node symbol, String text) {
        StackPane slot = new StackPane(symbol);
        slot.setMinWidth(20);
        HBox row = new HBox(8, slot, new Label(text));
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    private static Label marker(String letter, String background, String colour) {
        Label marker = new Label(letter);
        marker.getStyleClass().add("legend-marker");
        marker.setStyle("-fx-background-color: " + background + "; -fx-text-fill: " + colour + ";"
                + ("transparent".equals(background) ? " -fx-border-color: transparent; -fx-font-size: 12px;" : ""));
        return marker;
    }

    private static Region swatch(String shape, String style) {
        Region swatch = new Region();
        swatch.getStyleClass().add(shape);
        swatch.setStyle(style);
        return swatch;
    }

    private static Region line(String colour, boolean dashed) {
        return swatch("legend-line", dashed
                ? "-fx-background-color: transparent; -fx-border-color: " + colour
                        + "; -fx-border-style: dashed; -fx-border-width: 3 0 0 0;"
                : "-fx-background-color: " + colour + ";");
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
