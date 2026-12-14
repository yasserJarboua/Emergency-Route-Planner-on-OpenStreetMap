package com.erp;

import com.erp.api.AreaDownloadService;
import com.erp.api.DiskCache;
import com.erp.api.NominatimClient;
import com.erp.api.OverpassClient;
import com.erp.api.RateLimitedHttpClient;
import com.erp.api.TileLoader;
import com.erp.core.Area;
import com.erp.core.HttpFetcher;
import com.erp.core.RoadGraph;
import com.erp.core.Station;
import com.erp.db.Database;
import com.erp.db.JdbcAreaDao;
import com.erp.db.JdbcIncidentDao;
import com.erp.db.JdbcPoiDao;
import com.erp.db.JdbcScenarioDao;
import com.erp.db.ReportQueries;
import com.erp.dispatch.AmbulanceFleet;
import com.erp.dispatch.DispatchEngine;
import com.erp.dispatch.DispatchService;
import com.erp.dispatch.SimulatedClock;
import com.erp.osm.PoiExtractor;
import com.erp.overlay.ScenarioOverlay;
import com.erp.ui.AppHeader;
import com.erp.ui.Cards;
import com.erp.ui.dispatch.AmbulanceLayer;
import com.erp.ui.dispatch.DispatchPanel;
import com.erp.ui.dispatch.PoiLayer;
import com.erp.ui.dispatch.RouteLayer;
import com.erp.ui.live.AreaToolsView;
import com.erp.ui.live.CoverageLayer;
import com.erp.ui.live.CoverageTool;
import com.erp.ui.live.LiveChanges;
import com.erp.ui.live.OfflineBanner;
import com.erp.ui.live.RouteCompareLayer;
import com.erp.ui.live.ScenarioLibrary;
import com.erp.ui.map.AreaChooserScreen;
import com.erp.ui.map.AttributionLayer;
import com.erp.ui.map.MapControls;
import com.erp.ui.map.MapLegend;
import com.erp.ui.map.MapView;
import com.erp.ui.map.RoadLayer;
import com.erp.ui.map.TileLayer;
import com.erp.ui.reports.ReportsView;
import com.erp.ui.visualiser.VisualiserView;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Screen;
import javafx.stage.Stage;

@SuppressWarnings("PMD.CouplingBetweenObjects")
public final class App extends Application {
    private static final Instant SIMULATION_START = Instant.parse("2026-01-01T08:00:00Z");
    private static final int AMBULANCES_PER_STATION = 2;
    private static final Duration TIME_ON_SCENE = Duration.ofMinutes(10);

    private final Path dataDirectory;
    private final HttpFetcher suppliedHttp;
    private Database database;
    private MapView map;
    private TileLayer tiles;
    private VisualiserView visualiser;
    private OfflineBanner banner;
    private NominatimClient nominatim;
    private AppHeader header;
    private MapLegend legend;
    private ReportsView reports;
    private VBox areaTools;
    private VBox dispatchColumn;
    private Runnable fitArea = () -> {};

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
        tiles = new TileLayer(loader, map::requestRedraw, banner::show);
        map.setLayers(List.of(tiles, new AttributionLayer()));
        visualiser = new VisualiserView(loader, banner::show);
        header = new AppHeader();
        legend = new MapLegend();
        legend.setVisible(false);
        reports = new ReportsView(new ReportQueries(database));
        AreaChooserScreen chooser = new AreaChooserScreen(service, map, this::areaLoaded, banner::show);

        BorderPane root = new BorderPane();
        root.setTop(new VBox(header, banner));
        root.setCenter(new TabPane(tab("City map", cityPane(chooser)),
                tab("Algorithm visualiser", visualiser), reportsTab()));
        show(stage, root);
        if (!chooser.savedAreas().isEmpty()) {
            chooser.load(chooser.savedAreas().get(0));
        }
    }

    private Node cityPane(AreaChooserScreen chooser) {
        areaTools = new VBox(12, Cards.card("Map tools",
                Cards.placeholder("Load an area to report incidents, close streets and plan coverage.")));
        dispatchColumn = new VBox(12, Cards.card("Dispatch",
                Cards.placeholder("Load an area to dispatch ambulances.")));
        VBox leftContent = new VBox(chooser, areaTools);
        leftContent.getStyleClass().add("sidebar-content");
        dispatchColumn.getStyleClass().add("sidebar-content");
        StackPane mapFrame = new StackPane(map, new MapControls(map, () -> fitArea.run()), legend);
        mapFrame.getStyleClass().add("map-frame");
        BorderPane city = new BorderPane();
        city.setLeft(Cards.sidebar(leftContent, 340, false));
        city.setCenter(mapFrame);
        city.setRight(Cards.sidebar(dispatchColumn, 360, true));
        return city;
    }

    private Tab reportsTab() {
        Tab reportTab = tab("Reports", reports);
        reportTab.setOnSelectionChanged(e -> {
            if (reportTab.isSelected()) {
                reports.refresh();
            }
        });
        return reportTab;
    }

    private static Tab tab(String title, Node content) {
        Tab tab = new Tab(title, content);
        tab.setClosable(false);
        return tab;
    }

    private static void show(Stage stage, BorderPane root) {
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
    }

    private void areaLoaded(AreaDownloadService.LoadedArea loaded) {
        if (database == null) {
            return;
        }
        Area area = loaded.area();
        RoadGraph graph = loaded.graph();
        fitArea = () -> {
            map.viewport().fit(area.minLat(), area.minLon(), area.maxLat(), area.maxLon());
            map.redraw();
        };
        map.viewport().fit(area.minLat(), area.minLon(), area.maxLat(), area.maxLon());

        SimulatedClock clock = new SimulatedClock(SIMULATION_START);
        AmbulanceFleet fleet = new AmbulanceFleet(clock,
                AmbulanceFleet.ambulancesAt(loaded.stations(), AMBULANCES_PER_STATION));
        ScenarioOverlay overlay = new ScenarioOverlay();
        RouteLayer routes = new RouteLayer(graph);
        RouteCompareLayer compare = new RouteCompareLayer(graph);
        CoverageLayer coverageLayer = new CoverageLayer(graph);
        DispatchPanel panel = dispatchPanel(loaded, overlay, fleet, clock, routes);
        map.setLayers(List.of(tiles, new RoadLayer(graph), coverageLayer, compare, routes,
                new PoiLayer(loaded.stations(), loaded.hospitals()), new AmbulanceLayer(graph, fleet),
                new AttributionLayer()));

        int[] stationNodes = loaded.stations().stream().mapToInt(Station::nodeId).toArray();
        CoverageTool coverage = new CoverageTool(graph, overlay, stationNodes, coverageLayer);
        LiveChanges live = new LiveChanges(graph, overlay, routes, compare, coverage);
        ScenarioLibrary scenarios = new ScenarioLibrary(new JdbcScenarioDao(database), overlay, area.id(), clock::now);
        AreaToolsView tools = new AreaToolsView(live, coverage, scenarios, panel, map::redraw);
        map.setOnMapClicked(tools::mapClicked);
        areaTools.getChildren().setAll(tools);
        VBox.setVgrow(panel, Priority.ALWAYS);
        dispatchColumn.getChildren().setAll(panel);

        header.showArea(area.name(), loaded.stations().size(), loaded.hospitals().size(),
                loaded.stations().size() * AMBULANCES_PER_STATION);
        legend.setVisible(true);
        reports.showArea(area.id());
        visualiser.setArea(graph, overlay, area.minLat(), area.minLon(), area.maxLat(), area.maxLon());
        banner.hide();
    }

    private DispatchPanel dispatchPanel(AreaDownloadService.LoadedArea loaded, ScenarioOverlay overlay,
                                        AmbulanceFleet fleet, SimulatedClock clock, RouteLayer routes) {
        Area area = loaded.area();
        DispatchEngine engine = new DispatchEngine(loaded.graph(), overlay, fleet, loaded.hospitals(), TIME_ON_SCENE);
        DispatchService dispatch = new DispatchService(engine, new JdbcIncidentDao(database), clock, area.id());
        DispatchPanel panel = new DispatchPanel(loaded.graph(), dispatch, clock, routes, map::redraw);
        panel.enableAddressSearch(nominatim,
                new NominatimClient.Bounds(area.minLat(), area.minLon(), area.maxLat(), area.maxLon()));
        panel.setDistrictResolver((lat, lon) -> PoiExtractor.districtOf(loaded.places(), lat, lon, "Unknown"));
        return panel;
    }

    @Override
    public void stop() {
        if (database != null) {
            database.close();
            database = null;
        }
    }
}
