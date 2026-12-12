package com.erp.ui.map;

import com.erp.api.TileLoader;
import com.erp.core.ApiException;
import com.erp.core.MapLayer;
import com.erp.core.Viewport;
import com.erp.geo.WebMercator;
import java.io.ByteArrayInputStream;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import javafx.application.Platform;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;

public final class TileLayer implements MapLayer {

    private static final int MAX_WAITING = 80;
    private static final int MAX_CACHED_TILES = 400;

    private final TileLoader loader;
    private final Runnable repaint;
    private final Consumer<String> onError;
    private final Set<String> requested = ConcurrentHashMap.newKeySet();
    private final Map<String, Image> images = Collections.synchronizedMap(
            new LinkedHashMap<>(256, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, Image> eldest) {
                    if (size() > MAX_CACHED_TILES) {
                        requested.remove(eldest.getKey());
                        return true;
                    }
                    return false;
                }
            });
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
            return;
        }
        int zoom = view.zoom();
        int tilesPerSide = 1 << zoom;
        double left = WebMercator.x(view.centerLon(), zoom) - view.width() / 2;
        double top = WebMercator.y(view.centerLat(), zoom) - view.height() / 2;
        int firstColumn = (int) Math.floor(left / WebMercator.TILE_SIZE);
        int lastColumn = (int) Math.floor((left + view.width()) / WebMercator.TILE_SIZE);
        int firstRow = (int) Math.floor(top / WebMercator.TILE_SIZE);
        int lastRow = (int) Math.floor((top + view.height()) / WebMercator.TILE_SIZE);

        for (int column = firstColumn; column <= lastColumn; column++) {
            for (int row = firstRow; row <= lastRow; row++) {
                if (column < 0 || row < 0 || column >= tilesPerSide || row >= tilesPerSide) {
                    continue;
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
            return;
        }
        pool.submit(() -> {
            try {
                byte[] png = loader.tile(zoom, column, row);
                Image image = new Image(new ByteArrayInputStream(png));
                if (image.isError()) {
                    throw new ApiException("tile " + key + " is not a valid image", 0);
                }
                images.put(key, image);
                errorReported = false;
                Platform.runLater(repaint);
            } catch (ApiException | RuntimeException e) {
                requested.remove(key);
                if (!errorReported) {
                    errorReported = true;
                    Platform.runLater(() -> onError.accept("Map background unavailable: " + e.getMessage()));
                }
            }
        });
    }
}
