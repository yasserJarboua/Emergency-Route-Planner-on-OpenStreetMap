package com.erp.ui;
import com.erp.algo.Dijkstra;
import com.erp.core.Edge;
import com.erp.core.GraphOverlay;
import com.erp.core.MapLayer;
import com.erp.core.RoadGraph;
import com.erp.core.Route;
import com.erp.core.SearchObserver;
import com.erp.core.Viewport;
import com.erp.coverage.ReachableArea;
import com.erp.overlay.ScenarioOverlay;
import com.erp.testsupport.TestGraphs;
import com.erp.ui.live.CoverageLayer;
import com.erp.ui.live.RouteCompareLayer;
import com.erp.ui.map.RoadLayer;
import java.util.List;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;

@Tag("ui")
@ExtendWith(ApplicationExtension.class)
class VisualRegressionTest{
    private static final int WIDTH=400;
    private static final int HEIGHT=300;
    private Canvas canvas;
    @Start
    void start(Stage stage){
        canvas=new Canvas(WIDTH, HEIGHT);
        stage.setScene(new Scene(new StackPane(canvas),WIDTH,HEIGHT));
        stage.show();
    }
    private static Viewport viewportFor(RoadGraph g){
        double margin = 0.0004;
        return new LinearViewport(g.lat(0)-margin,g.lon(0)-margin,
            g.lat(8)+margin,g.lon(8)+margin,WIDTH,HEIGHT);
    }
    private WritableImage render(Viewport vp,List<MapLayer> layers) throws Exception{
        return FxTestSupport.onFxThread(()->{
            GraphicsContext gc=canvas.getGraphicsContext2D();
            gc.setFill(Color.web("#e9e9e4"));
            gc.fillRect(0,0,WIDTH,HEIGHT);
            for (MapLayer layer:layers){
                gc.save();
                layer.draw(gc,vp);
                gc.restore();
            }
            return canvas.snapshot(null,null);
        });
    }
    @Test
    void mapWithARoute() throws Exception{
        RoadGraph g = TestGraphs.smallGrid();
        Route before = new Dijkstra().find(g, GraphOverlay.EMPTY, 0, 2, SearchObserver.NONE);
        ScenarioOverlay overlay = new ScenarioOverlay();
        Edge closed = before.edges().get(1);
        overlay.closeStreet(g, closed);
        Route after = new Dijkstra().find(g, overlay, 0, 2, SearchObserver.NONE);
        RouteCompareLayer routes = new RouteCompareLayer(g);
        routes.showOld(List.of(before));
        routes.showNew(List.of(after));
        WritableImage image = render(viewportFor(g), List.of(new RoadLayer(g), routes));
        FxTestSupport.assertMatchesSnapshot(image, "route-layer");
    }
    @Test
    void mapWithTheCoverageLayer() throws Exception {
        RoadGraph g = TestGraphs.smallGrid();
        CoverageLayer coverage = new CoverageLayer(g);
        int[] stations = {0, 8};
        coverage.show(new ReachableArea(g, GraphOverlay.EMPTY, stations, 10), stations);
        coverage.showSuggestion(4);

        WritableImage image = render(viewportFor(g), List.of(new RoadLayer(g), coverage));
        FxTestSupport.assertMatchesSnapshot(image, "coverage-layer");
    }
    private static final class LinearViewport implements Viewport{
        private final double minLat;
        private final double minLon;
        private final double maxLat;
        private final double maxLon;
        private final double width;
        private final double height;
        LinearViewport(double minLat,double minLon,double maxLat,double maxLon,double width,double height){
            this.minLat=minLat;
            this.minLon=minLon;
            this.maxLat=maxLat;
            this.maxLon=maxLon;
            this.width=width;
            this.height=height;
        }
        @Override
        public double toX(double lat,double lon){
            return (lon-minLon)/(maxLon-minLon)*width;
        }
        @Override
        public double toY(double lat,double lon){
            return (maxLat-lat)/(maxLat-minLat)*height;
        }
        @Override
        public double toLat(double x,double y){
            return maxLat-y/height*(maxLat-minLat);
        }
        @Override
        public double toLon(double x,double y){
            return minLon+x/width*(maxLon-minLon);
        }
    }
}
