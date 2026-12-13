package com.erp.algo;
import static org.junit.jupiter.api.Assertions.assertTrue;
import com.erp.core.GraphOverlay;
import com.erp.core.RoadGraph;
import com.erp.core.SearchObserver;
import com.erp.osm.GraphBuilder;
import com.erp.osm.OsmParser;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;
import org.junit.jupiter.api.Test;

class AStarVisitsFewerNodesTest{
    @Test
    void aStarVisitsFewerNodesThanDijkstraOnTheDistrict() throws IOException{
        RoadGraph g=district();
        Dijkstra dijkstra=new Dijkstra();
        AStar aStar=new AStar();
        Random random=new Random(EquivalenceOn200PairsTest.SEED);
        long byDijkstra=0;
        long byAStar=0;
        for (int i=0;i<EquivalenceOn200PairsTest.PAIRS; i++){
            int from=random.nextInt(g.nodeCount());
            int to=random.nextInt(g.nodeCount());
            byDijkstra+=dijkstra.find(g, GraphOverlay.EMPTY, from, to, SearchObserver.NONE).visitedNodes();
            byAStar+=aStar.find(g, GraphOverlay.EMPTY, from, to, SearchObserver.NONE).visitedNodes();
        }
        System.out.println("[visited nodes on 200 trips] Dijkstra " + byDijkstra + ", A* "+byAStar);
        assertTrue(byAStar < byDijkstra, "A* visited " + byAStar + " nodes, Dijkstra "+byDijkstra);
    }
    @Test
    void altVisitsFewerNodesThanAStarOnTheDistrict() throws IOException {
        RoadGraph g = district();
        AStar aStar = new AStar();
        Alt alt = Alt.forGraph(g);
        Random random = new Random(EquivalenceOn200PairsTest.SEED);
        long byAStar = 0;
        long byAlt = 0;
        for (int i = 0; i < EquivalenceOn200PairsTest.PAIRS; i++) {
            int from = random.nextInt(g.nodeCount());
            int to = random.nextInt(g.nodeCount());
            byAStar += aStar.find(g, GraphOverlay.EMPTY, from, to, SearchObserver.NONE).visitedNodes();
            byAlt += alt.find(g, GraphOverlay.EMPTY, from, to, SearchObserver.NONE).visitedNodes();
        }
        System.out.println("[visited nodes on 200 trips] A* " + byAStar + ", ALT " + byAlt);
        assertTrue(byAlt < byAStar, "ALT visited " + byAlt + " nodes, A* " + byAStar);
    }

    private static RoadGraph district() throws IOException {
        try (InputStream input = Files.newInputStream(Path.of("data", "district.osm"))){
            return GraphBuilder.build(OsmParser.parse(input));
        }
    }
}
