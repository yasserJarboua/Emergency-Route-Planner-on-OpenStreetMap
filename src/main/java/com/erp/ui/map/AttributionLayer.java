package com.erp.ui.map;

import com.erp.core.MapLayer;
import com.erp.core.Viewport;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.TextAlignment;

/**
 * Writes "© OpenStreetMap contributors" in the bottom-right corner.
 * The licence of OpenStreetMap requires this credit to be visible on the map.
 * Put this layer last so nothing is drawn over it.
 */
public final class AttributionLayer implements MapLayer {

    public static final String TEXT = "© OpenStreetMap contributors";

    @Override
    public void draw(GraphicsContext gc, Viewport vp) {
        double width = gc.getCanvas().getWidth();
        double height = gc.getCanvas().getHeight();
        gc.setFill(Color.rgb(255, 255, 255, 0.8));
        gc.fillRect(width - 196, height - 20, 196, 20);
        gc.setFill(Color.rgb(40, 40, 40));
        gc.setFont(Font.font(12));
        gc.setTextAlign(TextAlignment.RIGHT);
        gc.fillText(TEXT, width - 6, height - 6);
    }
}
