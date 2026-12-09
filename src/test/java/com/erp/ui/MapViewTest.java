package com.erp.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.erp.core.MapLayer;
import com.erp.core.RoadGraph;
import com.erp.testsupport.TestGraphs;
import com.erp.ui.map.AttributionLayer;
import com.erp.ui.map.MapView;
import com.erp.ui.map.RoadLayer;
import java.util.ArrayList;
import java.util.List;
import javafx.scene.Scene;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;

/** The real MapView in a headless window: layers are drawn in order, clicks become positions. */
@Tag("ui")
@ExtendWith(ApplicationExtension.class)
class MapViewTest {

    private MapView map;

    @Start
    void start(Stage stage) {
        map = new MapView();
        stage.setScene(new Scene(map, 600, 400));
        stage.show();
    }

    @Test
    void canvasFollowsTheSizeOfTheWindow() throws Exception {
        double[] size = FxTestSupport.onFxThread(() -> new double[] {
                map.canvas().getWidth(), map.canvas().getHeight(), map.viewport().width(), map.viewport().height()});
        assertEquals(600, size[0], 1);
        assertEquals(400, size[1], 1);
        assertEquals(600, size[2], 1);
        assertEquals(400, size[3], 1);
    }

    @Test
    void layersAreDrawnInOrderAndTheLastOneIsOnTop() throws Exception {
        List<String> order = new ArrayList<>();
        MapLayer red = (gc, vp) -> {
            order.add("red");
            gc.setFill(Color.RED);
            gc.fillRect(0, 0, 600, 400);
        };
        MapLayer blue = (gc, vp) -> {
            order.add("blue");
            gc.setFill(Color.BLUE);
            gc.fillRect(0, 0, 300, 400);
        };
        WritableImage image = FxTestSupport.onFxThread(() -> {
            order.clear();
            map.setLayers(List.of(red, blue));
            return map.canvas().snapshot(null, null);
        });
        assertEquals(List.of("red", "blue"), order);
        assertEquals(Color.BLUE, image.getPixelReader().getColor(100, 200));     // blue covers red on the left
        assertEquals(Color.RED, image.getPixelReader().getColor(500, 200));
    }

    @Test
    void roadsAndAttributionAreDrawnWithoutError() throws Exception {
        RoadGraph g = TestGraphs.smallGrid();
        int last = g.nodeCount() - 1;
        WritableImage image = FxTestSupport.onFxThread(() -> {
            map.viewport().fit(g.lat(0), g.lon(0), g.lat(last), g.lon(last));
            map.setLayers(List.of(new RoadLayer(g), new AttributionLayer()));
            return map.canvas().snapshot(null, null);
        });
        assertNotNull(image);
        // The attribution box (bottom-right, almost white) is lighter than the map background.
        Color box = image.getPixelReader().getColor(408, 382);
        Color background = image.getPixelReader().getColor(5, 5);
        assertTrue(box.getBrightness() > background.getBrightness(), "attribution box expected, got " + box);
    }

    @Test
    void aClickIsReportedAsAPositionOnTheMap(FxRobot robot) throws Exception {
        double[] clicked = new double[2];
        FxTestSupport.onFxThread(() -> {
            map.viewport().setCenter(33.59, -7.62);
            map.setOnMapClicked((lat, lon) -> {
                clicked[0] = lat;
                clicked[1] = lon;
            });
            return null;
        });
        robot.clickOn(map);                                    // clicks the middle of the map
        FxTestSupport.onFxThread(() -> null);                  // wait until the click has been handled
        assertEquals(33.59, clicked[0], 0.001);
        assertEquals(-7.62, clicked[1], 0.001);
    }
}
