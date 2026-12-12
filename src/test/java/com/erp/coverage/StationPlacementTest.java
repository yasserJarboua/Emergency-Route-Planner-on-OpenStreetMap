package com.erp.coverage;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import com.erp.core.GraphOverlay;
import com.erp.core.RoadGraph;
import com.erp.osm.GraphBuilder;
import com.erp.osm.OsmParser;
import com.erp.testsupport.TestGraphs;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class StationPlacementTest{
    @Test
    void picksTheCandidateThatCoversTheMostUncoveredStreets(){
        RoadGraph g=TestGraphs.smallGrid();
        StationPlacement.Result best=StationPlacement.best(g,GraphOverlay.EMPTY,new int[] {0}, new int[] {1, 8},20);
        assertEquals(8,best.node());
        assertTrue(best.gainedMeters()>0);
    }
    @Test
    void gainIsZeroWhenEverythingIsAlreadyCovered(){
        RoadGraph g=TestGraphs.smallGrid();
        StationPlacement.Result best=StationPlacement.best(g,GraphOverlay.EMPTY,new int[] {0}, new int[] {4, 8},480);
        assertEquals(0.0,best.gainedMeters(),1e-9);
    }
    @Test
    void noCandidateGivesMinusOne(){
        assertEquals(-1, StationPlacement.best(TestGraphs.smallGrid(),GraphOverlay.EMPTY,new int[] {0}, new int[0],20).node());
    }
    @Test
    void gridCandidatesAreSpreadOverTheArea() throws IOException{
        RoadGraph g=TestGraphs.smallGrid();
        int[] candidates=StationPlacement.gridCandidates(g,2,2);
        assertEquals(4,candidates.length);
        int[] onDistrict=StationPlacement.gridCandidates(district(),6,6);
        assertTrue(onDistrict.length>10 && onDistrict.length<=36);
    }
    @Test
    void addingTheSuggestedStationIncreasesCoverageOnTheDistrict() throws IOException{
        RoadGraph g=district();
        int[] existing={0};
        double limit=60;
        StationPlacement.Result best=StationPlacement.best(g,GraphOverlay.EMPTY,existing,StationPlacement.gridCandidates(g,6,6),limit);
        double before=new ReachableArea(g, GraphOverlay.EMPTY, existing, limit).coveredMeters();
        double after=new ReachableArea(g, GraphOverlay.EMPTY, new int[] {0, best.node()}, limit).coveredMeters();
        assertEquals(before+best.gainedMeters(),after,1e-3);
    }
    private static RoadGraph district() throws IOException{
        try (InputStream input=Files.newInputStream(Path.of("data", "district.osm"))){
            return GraphBuilder.build(OsmParser.parse(input));
        }
    }
}
