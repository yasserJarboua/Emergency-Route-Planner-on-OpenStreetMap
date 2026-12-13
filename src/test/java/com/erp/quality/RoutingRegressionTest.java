package com.erp.quality;

import com.erp.algo.AStar;
import com.erp.algo.Alt;
import com.erp.algo.BidirectionalDijkstra;
import com.erp.algo.Dijkstra;
import com.erp.core.GraphOverlay;
import com.erp.core.PathFinder;
import com.erp.core.RoadGraph;
import com.erp.core.Route;
import com.erp.core.SearchObserver;
import com.erp.osm.GraphBuilder;
import com.erp.osm.OsmParser;
import com.erp.testsupport.TestGraphs;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class RoutingRegressionTest {
    private static Map<String, RoadGraph> graphs;

    static RoadGraph loadDistrict() throws IOException {
        try (InputStream input = Files.newInputStream(Path.of("data", "district.osm"))) {
            return GraphBuilder.build(OsmParser.parse(input));
        }
    }

    @BeforeAll
    static void loadGraphs() throws IOException {
        graphs = Map.of("smallGrid", TestGraphs.smallGrid(),
                "oneWayTrap", TestGraphs.oneWayTrap(),
                "riverWithBridge", TestGraphs.riverWithBridge(),
                "district", loadDistrict());
    }

    @ParameterizedTest(name = "{0}: {1} -> {2} = {3} s")
    @CsvFileSource(files = "data/reference-trips.csv", numLinesToSkip = 1)
    void travelTimeOfEveryReferenceTripIsUnchanged(String graphName, int origin, int destination,
                                                   double expectedSeconds) {
        RoadGraph graph = graphs.get(graphName);
        assertNotNull(graph, "Unknown graph in reference-trips.csv: " + graphName);

        for (PathFinder finder : new PathFinder[] {new Dijkstra(), new AStar(), new BidirectionalDijkstra(),
                Alt.forGraph(graph)}) {
            Route route = finder.find(graph, GraphOverlay.EMPTY, origin, destination, SearchObserver.NONE);

            assertEquals(expectedSeconds, route.totalSeconds(), 1e-6,
                    () -> finder.getClass().getSimpleName() + ": travel time changed for " + graphName + " "
                            + origin + " -> " + destination);
        }
    }
}
