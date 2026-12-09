package com.erp.ui.map;

import com.erp.api.TileLoader;
import com.erp.core.ApiException;
import com.erp.core.MapLayer;
import com.erp.core.Viewport;
import com.erp.geo.WebMercator;
import java.io.ByteArrayInputStream;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import javafx.application.Platform;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;

/**
 * The background of the map: OpenStreetMap pictures of 256 x 256 pixels ("tiles").
 *
 * draw() works out which tiles cover the screen. A tile already in memory is
 * drawn at once. A missing tile is requested on a background thread (so the map
 * never freezes); when it arrives the map is asked to repaint.
 *
 * Tiles come through the shared HTTP client: one request per second, then the
 * disk cache. The first visit of a place fills in slowly; later visits are instant.
 */
public final class TileLayer implements MapLayer {

    private static final int MAX_WAITING = 80;

    private final TileLoader loader;
    private final Runnable repaint;
    private final Consumer<String> onError;
    private final Map<String, Image> images = new ConcurrentHashMap<>();
    private final Set<String> requested = ConcurrentHashMap.newKeySet();
    private final ExecutorService pool = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "erp-tiles");
        t.setDaemon(true);
        return t;
    });
    private volatile boolean errorReported = false;

    public TileLayer(TileLoader loader, Runnable repaint, Consumer<String> onError) {
        this.loader = loader;
        this.repaint = repaint;
        this.onError = onError;
    }

    @Override
    public void draw(GraphicsContext gc, Viewport vp) {
        if (!(vp instanceof MercatorViewport view)) {
            return;                               // tiles only make sense in the Mercator projection
        }
        int zoom = view.zoom();
        int tilesPerSide = 1 << zoom;
        // World pixel of the top-left corner of the screen.
        double left = WebMercator.x(view.centerLon(), zoom) - view.width() / 2;
        double top = WebMercator.y(view.centerLat(), zoom) - view.height() / 2;
        int firstColumn = (int) Math.floor(left / WebMercator.TILE_SIZE);
        int lastColumn = (int) Math.floor((left + view.width()) / WebMercator.TILE_SIZE);
        int firstRow = (int) Math.floor(top / WebMercator.TILE_SIZE);
        int lastRow = (int) Math.floor((top + view.height()) / WebMercator.TILE_SIZE);

        for (int column = firstColumn; column <= lastColumn; column++) {
            for (int row = firstRow; row <= lastRow; row++) {
                if (column < 0 || row < 0 || column >= tilesPerSide || row >= tilesPerSide) {
                    continue;                     // outside the world
                }
                String key = zoom + "/" + column + "/" + row;
                Image image = images.get(key);
                if (image != null) {
                    gc.drawImage(image, column * WebMercator.TILE_SIZE - left, row * WebMercator.TILE_SIZE - top,
                            WebMercator.TILE_SIZE, WebMercator.TILE_SIZE);
                } else {
                    request(key, zoom, column, row);
                }
            }
        }
    }

    private void request(String key, int zoom, int column, int row) {
        if (requested.size() - images.size() > MAX_WAITING || !requested.add(key)) {
            return;                               // already asked, or too many tiles waiting
        }
        pool.submit(() -> {
            try {
                byte[] png = loader.tile(zoom, column, row);
                images.put(key, new Image(new ByteArrayInputStream(png)));
                Platform.runLater(repaint);
            } catch (ApiException e) {
                requested.remove(key);            // may be asked again later
                if (!errorReported) {
                    errorReported = true;         // one message is enough
                    Platform.runLater(() -> onError.accept("Map background unavailable: " + e.getMessage()));
                }
            }
        });
    }
}
