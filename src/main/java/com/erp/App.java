package com.erp;

import com.erp.api.AreaDownloadService;
import com.erp.api.DiskCache;
import com.erp.api.OverpassClient;
import com.erp.api.RateLimitedHttpClient;
import com.erp.api.TileLoader;
import com.erp.core.Area;
import com.erp.core.GraphOverlay;
import com.erp.core.HttpFetcher;
import com.erp.db.Database;
import com.erp.db.JdbcAreaDao;
import com.erp.db.JdbcPoiDao;
import com.erp.ui.dispatch.PoiLayer;
import com.erp.ui.live.OfflineBanner;
import com.erp.ui.map.AreaChooserScreen;
import com.erp.ui.map.AttributionLayer;
import com.erp.ui.map.MapView;
import com.erp.ui.map.RoadLayer;
import com.erp.ui.map.TileLayer;
import com.erp.ui.visualiser.VisualiserView;
import java.nio.file.Path;
import java.util.List;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.layout.BorderPane;
import javafx.stage.Stage;

/** P1's city workflow, adapted from the ZIP entry point to the current team contracts. */
public final class App extends Application {
    private final Path dataDirectory;
    private final HttpFetcher suppliedHttp;
    private Database database;
    private MapView map;
    private TileLayer tiles;
    private VisualiserView visualiser;
    private OfflineBanner banner;

    public App() {
        this(Path.of(System.getProperty("erp.dataDir",
                Path.of(System.getProperty("user.home"), ".emergency-route-planner").toString())), null);
    }

    /** Isolated storage and HTTP injection for the application startup test. */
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

        BorderPane city = new BorderPane();
        city.setCenter(map);
        city.setRight(chooser);
        Tab cityTab = new Tab("City map", city);
        cityTab.setClosable(false);
        Tab algorithmTab = new Tab("Algorithm visualiser", visualiser);
        algorithmTab.setClosable(false);
        BorderPane root = new BorderPane();
        root.setTop(banner);
        root.setCenter(new TabPane(cityTab, algorithmTab));
        Scene scene = new Scene(root, 1300, 820);
        if (App.class.getResource("/ui/styles.css") != null) {
            scene.getStylesheets().add(App.class.getResource("/ui/styles.css").toExternalForm());
        }
        stage.setTitle("Emergency Route Planner");
        stage.setScene(scene);
        stage.setOnCloseRequest(event -> stop());
        stage.show();
        if (!chooser.savedAreas().isEmpty()) {
            chooser.load(chooser.savedAreas().get(0));
        }
    }

    private void areaLoaded(AreaDownloadService.LoadedArea loaded) {
        if (database == null) return;
        Area area = loaded.area();
        map.viewport().fit(area.minLat(), area.minLon(), area.maxLat(), area.maxLon());
        map.setLayers(List.of(tiles, new RoadLayer(loaded.graph()),
                new PoiLayer(loaded.stations(), loaded.hospitals()), new AttributionLayer()));
        visualiser.setArea(loaded.graph(), GraphOverlay.EMPTY,
                area.minLat(), area.minLon(), area.maxLat(), area.maxLon());
        banner.hide();
    }

    @Override
    public void stop() {
        if (database != null) {
            database.close();
            database = null;
        }
    }
}
