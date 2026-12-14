package com.erp.ui.map;

import com.erp.core.MapLayer;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import javafx.application.Platform;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;

public final class MapView extends Pane {

    private final Canvas canvas = new Canvas(400, 300);
    /** Transparent canvas on top for layers that change often (animations), so the base map is not redrawn. */
    private final Canvas overlay = new Canvas(400, 300);
    private final MercatorViewport viewport;
    private List<MapLayer> layers = new ArrayList<>();
    private List<MapLayer> overlayLayers = new ArrayList<>();
    private BiConsumer<Double, Double> onMapClicked;
    private Runnable onViewChanged = () -> { };
    private boolean redrawPending;
    private double lastX;
    private double lastY;

    public MapView() {
        this(new MercatorViewport());
    }

    public MapView(MercatorViewport viewport) {
        this.viewport = viewport;
        overlay.setMouseTransparent(true);
        getChildren().addAll(canvas, overlay);
        setMinSize(0, 0);
        setPrefSize(400, 300);
        widthProperty().addListener((property, before, after) -> fitCanvas());
        heightProperty().addListener((property, before, after) -> fitCanvas());

        canvas.setOnMousePressed(e -> {
            lastX = e.getX();
            lastY = e.getY();
        });
        canvas.setOnMouseDragged(e -> {
            viewport.pan(e.getX() - lastX, e.getY() - lastY);
            lastX = e.getX();
            lastY = e.getY();
            requestRedraw();
            onViewChanged.run();
        });
        canvas.setOnMouseClicked(e -> {
            if (e.isStillSincePress() && onMapClicked != null) {
                onMapClicked.accept(viewport.toLat(e.getX(), e.getY()), viewport.toLon(e.getX(), e.getY()));
            }
        });
        canvas.setOnScroll(e -> {
            if (e.getDeltaY() != 0) {
                viewport.zoomAt(e.getX(), e.getY(), e.getDeltaY() > 0 ? 1 : -1);
                requestRedraw();
                onViewChanged.run();
            }
        });
    }

    private void fitCanvas() {
        canvas.setWidth(getWidth());
        canvas.setHeight(getHeight());
        overlay.setWidth(getWidth());
        overlay.setHeight(getHeight());
        viewport.setSize(getWidth(), getHeight());
        redraw();
    }

    /** Redraws everything now. */
    public void redraw() {
        redrawPending = false;
        GraphicsContext gc = canvas.getGraphicsContext2D();
        gc.setFill(Color.web("#e9e9e4"));
        gc.fillRect(0, 0, canvas.getWidth(), canvas.getHeight());
        paint(gc, layers);
        redrawOverlay();
    }

    /**
     * Redraws everything soon, once: many calls in a row (mouse drags, tiles arriving) cost a single redraw.
     */
    public void requestRedraw() {
        if (!redrawPending) {
            redrawPending = true;
            Platform.runLater(() -> {
                if (redrawPending) {
                    redraw();
                }
            });
        }
    }

    /** Redraws only the overlay layers; the base map stays as it is. */
    public void redrawOverlay() {
        GraphicsContext gc = overlay.getGraphicsContext2D();
        gc.clearRect(0, 0, overlay.getWidth(), overlay.getHeight());
        paint(gc, overlayLayers);
    }

    private void paint(GraphicsContext gc, List<MapLayer> list) {
        for (MapLayer layer : list) {
            gc.save();
            layer.draw(gc, viewport);
            gc.restore();
        }
    }

    public void setLayers(List<MapLayer> layers) {
        setLayers(layers, List.of());
    }

    /** {@code base} is drawn on the map canvas; {@code overlay} on a transparent canvas above it. */
    public void setLayers(List<MapLayer> base, List<MapLayer> overlay) {
        this.layers = new ArrayList<>(base);
        this.overlayLayers = new ArrayList<>(overlay);
        redraw();
    }

    public void setOnMapClicked(BiConsumer<Double, Double> handler) {
        this.onMapClicked = handler;
    }

    public void setOnViewChanged(Runnable handler) {
        this.onViewChanged = handler;
    }

    public MercatorViewport viewport() {
        return viewport;
    }

    public Canvas canvas() {
        return canvas;
    }
}
