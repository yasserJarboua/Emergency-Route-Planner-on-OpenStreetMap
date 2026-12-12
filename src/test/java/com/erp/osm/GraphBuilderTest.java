package com.erp.osm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.erp.core.Edge;
import com.erp.geo.Haversine;
import java.io.IOException;
import org.junit.jupiter.api.Test;

class GraphBuilderTest {

    @Test
    void twoWayStreetGivesTwoEdges() throws IOException {
        InMemoryRoadGraph g = GraphBuilder.buildRaw(OsmParserTest.load("two-way-street.osm"));
        assertEquals(2, g.nodeCount());
        assertEquals(2, g.edgeCount());
        assertEquals(1, g.outgoing(0).size());
        assertEquals(1, g.outgoing(1).size());
        assertEquals(1, g.outgoing(0).get(0).to());
        assertEquals(0, g.outgoing(1).get(0).to());
    }

    @Test
    void oneWayStreetGivesOneEdge() throws IOException {
        InMemoryRoadGraph g = GraphBuilder.buildRaw(OsmParserTest.load("one-way-street.osm"));
        assertEquals(1, g.edgeCount());
        assertEquals(1, g.outgoing(0).size());
        assertEquals(0, g.outgoing(1).size());
        assertEquals(1, g.incoming(1).size());
    }

    @Test
    void reversedOneWayGivesTheEdgeInTheOtherDirection() throws IOException {
        OsmData data = OsmParserTest.parse("<osm><node id='1' lat='33.59' lon='-7.62'/>"
                + "<node id='2' lat='33.59' lon='-7.619'/><way id='1'><nd ref='1'/><nd ref='2'/>"
                + "<tag k='highway' v='residential'/><tag k='oneway' v='-1'/></way></osm>");
        InMemoryRoadGraph g = GraphBuilder.buildRaw(data);
        assertEquals(1, g.edgeCount());
        assertEquals(0, g.outgoing(0).size());
        assertEquals(1, g.outgoing(1).size());
    }

    @Test
    void travelTimeIsLengthDividedBySpeed() throws IOException {
        InMemoryRoadGraph g = GraphBuilder.buildRaw(OsmParserTest.load("two-way-street.osm"));
        Edge e = g.outgoing(0).get(0);
        double meters = Haversine.meters(33.59, -7.62, 33.59, -7.619);
        assertEquals(meters, e.meters(), 1e-6);
        assertEquals(meters / 10.0, e.seconds(), 1e-6);
        assertEquals("Rue des Tests", e.streetName());
        assertEquals(10.0, g.maxSpeedMps(), 1e-9);
    }

    @Test
    void missingSpeedLimitUsesTheDefaultOfTheRoadType() throws IOException {
        InMemoryRoadGraph g = GraphBuilder.buildRaw(OsmParserTest.load("missing-maxspeed.osm"));
        assertEquals(30 / 3.6, speedOf(g, "Rue Lente"), 1e-6);
        assertEquals(60 / 3.6, speedOf(g, "Boulevard Rapide"), 1e-6);
        assertEquals(40 / 3.6, speedOf(g, "Boulevard Limite"), 1e-6);
    }

    @Test
    void speedTagFormats() {
        assertEquals(50, SpeedDefaults.kmh(RoadType.RESIDENTIAL, "50"), 1e-9);
        assertEquals(50, SpeedDefaults.kmh(RoadType.RESIDENTIAL, "50 km/h"), 1e-9);
        assertEquals(48.28, SpeedDefaults.kmh(RoadType.RESIDENTIAL, "30 mph"), 0.01);
        assertEquals(30, SpeedDefaults.kmh(RoadType.RESIDENTIAL, "walk"), 1e-9);
        assertEquals(30, SpeedDefaults.kmh(RoadType.RESIDENTIAL, null), 1e-9);
        assertEquals(50, SpeedDefaults.kmh(RoadType.RESIDENTIAL, "50;30"), 1e-9);
        assertEquals(48.28, SpeedDefaults.kmh(RoadType.RESIDENTIAL, "30 mph;20 mph"), 0.01);
        assertEquals(50, SpeedDefaults.kmh(RoadType.RESIDENTIAL, "FR:50"), 1e-9);
        assertEquals(30, SpeedDefaults.kmh(RoadType.RESIDENTIAL, "none"), 1e-9);
    }

    @Test
    void footpathsAreNotRoads() throws IOException {
        InMemoryRoadGraph g = GraphBuilder.buildRaw(OsmParserTest.load("unconnected-street.osm"));
        for (int n = 0; n < g.nodeCount(); n++) {
            for (Edge e : g.outgoing(n)) {
                assertTrue(!e.streetName().isEmpty(), "the footway has no name and must not be an edge");
            }
        }
    }

    @Test
    void unconnectedStreetsAreRemoved() throws IOException {
        OsmData data = OsmParserTest.load("unconnected-street.osm");
        assertEquals(6, GraphBuilder.buildRaw(data).nodeCount());
        InMemoryRoadGraph g = GraphBuilder.build(data);
        assertEquals(3, g.nodeCount());
        assertEquals(6, g.edgeCount());
        for (int n = 0; n < g.nodeCount(); n++) {
            for (Edge e : g.outgoing(n)) {
                assertEquals("Triangle", e.streetName());
            }
        }
    }

    @Test
    void roundaboutIsOneWay() throws IOException {
        OsmData data = OsmParserTest.parse("<osm><node id='1' lat='33.59' lon='-7.62'/>"
                + "<node id='2' lat='33.59' lon='-7.619'/><way id='1'><nd ref='1'/><nd ref='2'/>"
                + "<tag k='highway' v='primary'/><tag k='junction' v='roundabout'/></way></osm>");
        assertEquals(1, GraphBuilder.buildRaw(data).edgeCount());
    }

    private static double speedOf(InMemoryRoadGraph g, String street) {
        for (Edge e : g.edges()) {
            if (e.streetName().equals(street)) {
                return e.meters() / e.seconds();
            }
        }
        throw new AssertionError("street not found: " + street);
    }
}
