package com.erp.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.erp.ui.map.MercatorViewport;
import org.junit.jupiter.api.Test;

class MercatorViewportTest {

    private static MercatorViewport viewport() {
        MercatorViewport vp = new MercatorViewport();
        vp.setSize(800, 600);
        vp.setCenter(33.5731, -7.5898);
        vp.setZoom(14);
        return vp;
    }

    @Test
    void theCentreIsInTheMiddleOfTheScreen() {
        MercatorViewport vp = viewport();
        assertEquals(400, vp.toX(33.5731, -7.5898), 1e-6);
        assertEquals(300, vp.toY(33.5731, -7.5898), 1e-6);
    }

    @Test
    void northIsUpAndEastIsRight() {
        MercatorViewport vp = viewport();
        assertTrue(vp.toY(33.58, -7.5898) < 300);
        assertTrue(vp.toX(33.5731, -7.58) > 400);
    }

    @Test
    void pixelToPositionAndBack() {
        MercatorViewport vp = viewport();
        double lat = vp.toLat(123, 456);
        double lon = vp.toLon(123, 456);
        assertEquals(123, vp.toX(lat, lon), 1e-6);
        assertEquals(456, vp.toY(lat, lon), 1e-6);
    }

    @Test
    void draggingMovesTheContentWithTheMouse() {
        MercatorViewport vp = viewport();
        double lat = vp.toLat(200, 200);
        double lon = vp.toLon(200, 200);
        vp.pan(50, -30);                                       // drag 50 px right, 30 px up
        assertEquals(250, vp.toX(lat, lon), 1e-6);
        assertEquals(170, vp.toY(lat, lon), 1e-6);
    }

    @Test
    void zoomKeepsThePointUnderTheMouse() {
        MercatorViewport vp = viewport();
        double lat = vp.toLat(650, 120);
        double lon = vp.toLon(650, 120);
        vp.zoomAt(650, 120, 1);
        assertEquals(15, vp.zoom());
        assertEquals(650, vp.toX(lat, lon), 1e-6);
        assertEquals(120, vp.toY(lat, lon), 1e-6);
        vp.zoomAt(650, 120, -3);
        assertEquals(12, vp.zoom());
        assertEquals(650, vp.toX(lat, lon), 1e-6);
    }

    @Test
    void zoomStaysWithinLimits() {
        MercatorViewport vp = viewport();
        vp.zoomAt(400, 300, 50);
        assertEquals(MercatorViewport.MAX_ZOOM, vp.zoom());
        vp.zoomAt(400, 300, -50);
        assertEquals(MercatorViewport.MIN_ZOOM, vp.zoom());
    }

    @Test
    void fitShowsTheWholeRectangle() {
        MercatorViewport vp = viewport();
        vp.fit(33.565, -7.650, 33.590, -7.615);
        assertEquals((33.565 + 33.590) / 2, vp.centerLat(), 1e-9);
        for (double[] corner : new double[][] {{33.565, -7.650}, {33.590, -7.615}}) {
            double x = vp.toX(corner[0], corner[1]);
            double y = vp.toY(corner[0], corner[1]);
            assertTrue(x >= 0 && x <= 800 && y >= 0 && y <= 600, "corner outside the screen: " + x + "," + y);
        }
        assertTrue(vp.zoom() >= 13, "a 3 km district should be shown at zoom 13 or closer, got " + vp.zoom());
    }
}
