package com.erp.ui.dispatch;

import com.erp.core.Hospital;
import com.erp.core.MapLayer;
import com.erp.core.Station;
import com.erp.core.Viewport;
import java.util.List;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;

/** Hospitals (white square, red H) and ambulance stations (blue square, white S). */
public final class PoiLayer implements MapLayer {

    private final List<Station> stations;
    private final List<Hospital> hospitals;

    public PoiLayer(List<Station> stations, List<Hospital> hospitals) {
        this.stations = stations;
        this.hospitals = hospitals;
    }

    @Override
    public void draw(GraphicsContext gc, Viewport vp) {
        gc.setFont(Font.font(11));
        for (Hospital h : hospitals) {
            marker(gc, vp.toX(h.lat(), h.lon()), vp.toY(h.lat(), h.lon()), Color.WHITE, Color.rgb(200, 30, 30),
                    "H", h.name());
        }
        for (Station s : stations) {
            marker(gc, vp.toX(s.lat(), s.lon()), vp.toY(s.lat(), s.lon()), Color.rgb(30, 90, 200), Color.WHITE,
                    "S", s.name());
        }
    }

    private static void marker(GraphicsContext gc, double x, double y, Color background, Color letterColour,
                               String letter, String name) {
        gc.setFill(background);
        gc.fillRect(x - 8, y - 8, 16, 16);
        gc.setStroke(Color.rgb(40, 40, 40));
        gc.setLineWidth(1);
        gc.strokeRect(x - 8, y - 8, 16, 16);
        gc.setFill(letterColour);
        gc.fillText(letter, x - 4, y + 4);
        if (!name.isEmpty()) {
            gc.setFill(Color.rgb(30, 30, 30));
            gc.fillText(name, x + 11, y + 4);
        }
    }
}
