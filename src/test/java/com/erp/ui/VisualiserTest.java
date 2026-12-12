package com.erp.ui;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import com.erp.algo.AStar;
import com.erp.algo.Dijkstra;
import com.erp.core.GraphOverlay;
import com.erp.core.RoadGraph;
import com.erp.core.Route;
import com.erp.osm.GraphBuilder;
import com.erp.osm.OsmParser;
import com.erp.testsupport.TestGraphs;
import com.erp.ui.visualiser.PlaybackController;
import com.erp.ui.visualiser.SearchRecorder;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class VisualiserTest{
    @Test
    void recorderKeepsEveryStepInOrder(){
        RoadGraph g=TestGraphs.smallGrid();
        SearchRecorder recorder=new SearchRecorder();
        Route route=new Dijkstra().find(g,GraphOverlay.EMPTY,0,8,recorder);
        assertEquals(route.visitedNodes(),recorder.visitedNodes());
        assertTrue(recorder.events().get(0).isVisit());
        assertEquals(0,recorder.events().get(0).node());
        assertEquals(40.0,recorder.maxSeconds(),1e-9);
        assertEquals(recorder.visitedNodes(),recorder.visitedUpTo(recorder.events().size()));
        assertEquals(1,recorder.visitedUpTo(1));
        for (SearchRecorder.Event e:recorder.events()){
            assertTrue(e.seconds()>=0 && e.seconds()<=40.0);
        }
    }
    @Test
    void dijkstraAndAStarComparedOnTheSameTrip() throws IOException{
        RoadGraph g=district();
        int from=0;
        int to=g.nodeCount()-1;
        SearchRecorder byDijkstra=new SearchRecorder();
        SearchRecorder byAStar=new SearchRecorder();
        Route d=new Dijkstra().find(g, GraphOverlay.EMPTY, from, to, byDijkstra);
        Route a=new AStar().find(g, GraphOverlay.EMPTY, from, to, byAStar);
        assertEquals(d.totalSeconds(), a.totalSeconds(), 1e-6);
        assertTrue(byAStar.visitedNodes() <= byDijkstra.visitedNodes());
    }
    @Test
    void playPauseStepAndSpeed(){
        PlaybackController player=new PlaybackController(100);
        player.setEventsPerTick(30);
        player.tick();
        assertEquals(0, player.position());
        player.play();
        player.tick();
        player.tick();
        assertEquals(60, player.position());
        player.pause();
        player.tick();
        assertEquals(60, player.position());
        player.step();
        assertEquals(61, player.position());
        assertFalse(player.isPlaying());
        player.play();
        player.tick();
        player.tick();
        assertEquals(100, player.position());
        assertTrue(player.isFinished());
        assertFalse(player.isPlaying());
        player.play();
        assertEquals(0, player.position());
        player.reset();
        assertFalse(player.isPlaying());
    }
    private static RoadGraph district() throws IOException{
        try (InputStream input=Files.newInputStream(Path.of("data", "district.osm"))){
            return GraphBuilder.build(OsmParser.parse(input));
        }
    }
}
