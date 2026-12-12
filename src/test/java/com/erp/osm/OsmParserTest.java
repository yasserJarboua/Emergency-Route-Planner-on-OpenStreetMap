package com.erp.osm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;

class OsmParserTest {

    static OsmData load(String resource) throws IOException {
        try (InputStream in = OsmParserTest.class.getResourceAsStream("/osm/" + resource)) {
            return OsmParser.parse(in);
        }
    }

    static OsmData parse(String xml) throws IOException {
        return OsmParser.parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void readsNodesWithTheirPosition() throws IOException {
        OsmData data = load("two-way-street.osm");
        assertEquals(2, data.nodes().size());
        assertEquals(33.59, data.nodes().get(1L)[0], 1e-9);
        assertEquals(-7.619, data.nodes().get(2L)[1], 1e-9);
    }

    @Test
    void readsAWayWithItsPointsInOrderAndItsTags() throws IOException {
        OsmData data = load("two-way-street.osm");
        assertEquals(1, data.ways().size());
        OsmData.Way way = data.ways().get(0);
        assertEquals(100L, way.id());
        assertEquals(List.of(1L, 2L), way.nodeIds());
        assertEquals("residential", way.tags().get("highway"));
        assertEquals("Rue des Tests", way.tags().get("name"));
    }

    @Test
    void keepsTaggedNodesAsPoints() throws IOException {
        OsmData data = parse("<osm><node id='7' lat='33.5' lon='-7.6'><tag k='amenity' v='hospital'/>"
                + "<tag k='name' v='CHU'/></node><node id='8' lat='33.6' lon='-7.6'/></osm>");
        assertEquals(2, data.nodes().size());
        assertEquals(1, data.points().size());
        assertEquals("CHU", data.points().get(0).tags().get("name"));
    }

    @Test
    void brokenXmlIsReportedAsAnIOException() {
        assertThrows(IOException.class, () -> parse("<osm><node id='1' lat='33.5'"));
        assertThrows(IOException.class, () -> parse("<osm><node id='1' lat='abc' lon='1'/></osm>"));
    }

    @Test
    void aLaterUntaggedNodeRemovesItsEarlierPoiTags() throws IOException {
        OsmData data = parse("<osm><node id='7' lat='33.5' lon='-7.6'>"
                + "<tag k='amenity' v='hospital'/></node>"
                + "<node id='7' lat='33.6' lon='-7.7'/></osm>");
        assertEquals(1, data.nodes().size());
        assertEquals(33.6, data.nodes().get(7L)[0], 1e-9);
        assertEquals(0, data.points().size());
    }
}
