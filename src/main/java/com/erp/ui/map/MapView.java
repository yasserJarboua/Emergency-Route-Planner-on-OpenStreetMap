package com.erp.ui.map;

import com.erp.core.MapLayer;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;

public final class MapView extends Pane {

    private final Canvas canvas = new Canvas(400, 300);
    private final MercatorViewport viewport;
    private List<MapLayer> layers = new ArrayList<>();
    private BiConsumer<Double, Double> onMapClicked;
    private Runnable onViewChanged = () -> { };
    private double lastX;
    private double lastY;

    public MapView() {
        this(new MercatorViewport());
    }

    public MapView(MercatorViewport viewport) {
        this.viewport = viewport;
        getChildren().add(canvas);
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
            redraw();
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
                redraw();
                onViewChanged.run();
            }
        });
    }

    private void fitCanvas() {
        canvas.setWidth(getWidth());
        canvas.setHeight(getHeight());
        viewport.setSize(getWidth(), getHeight());
        redraw();
    }

    public void redraw() {
        GraphicsContext gc = canvas.getGraphicsContext2D();
        gc.setFill(Color.web("#e9e9e4"));
        gc.fillRect(0, 0, canvas.getWidth(), canvas.getHeight());
        for (MapLayer layer : layers) {
            gc.save();
            layer.draw(gc, viewport);
            gc.restore();
        }
    }

    public void setLayers(List<MapLayer> layers) {
        this.layers = new ArrayList<>(layers);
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
