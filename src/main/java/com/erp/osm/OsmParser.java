package com.erp.osm;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;

/**
 * Reads an OSM XML file with StAX, the streaming XML parser of Java SE.
 *
 * StAX hands us one element at a time ("start of node", "start of tag", "end of way"...),
 * so a file of many megabytes is read without loading the whole document in memory.
 *
 * An OSM file looks like this:
 * <pre>
 *   &lt;node id="1" lat="33.59" lon="-7.62"/&gt;
 *   &lt;node id="9" lat="33.58" lon="-7.61"&gt;&lt;tag k="amenity" v="hospital"/&gt;&lt;/node&gt;
 *   &lt;way id="100"&gt;&lt;nd ref="1"/&gt;&lt;nd ref="2"/&gt;&lt;tag k="highway" v="residential"/&gt;&lt;/way&gt;
 * </pre>
 */
public final class OsmParser {

    private OsmParser() {}

    public static OsmData parse(InputStream in) throws IOException {
        Map<Long, double[]> nodes = new HashMap<>();
        List<OsmData.Way> ways = new ArrayList<>();
        Map<Long, OsmData.Point> points = new LinkedHashMap<>();

        // State of the element we are inside of.
        long id = 0;
        double lat = 0;
        double lon = 0;
        Map<String, String> tags = null;   // null when we are not inside a node or a way
        List<Long> refs = null;            // null when we are not inside a way

        try {
            XMLInputFactory factory = XMLInputFactory.newInstance();
            factory.setProperty(XMLInputFactory.SUPPORT_DTD, false);
            factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
            XMLStreamReader xml = factory.createXMLStreamReader(in);
            while (xml.hasNext()) {
                int event = xml.next();
                if (event == XMLStreamConstants.START_ELEMENT) {
                    switch (xml.getLocalName()) {
                        case "node" -> {
                            id = Long.parseLong(xml.getAttributeValue(null, "id"));
                            lat = Double.parseDouble(xml.getAttributeValue(null, "lat"));
                            lon = Double.parseDouble(xml.getAttributeValue(null, "lon"));
                            nodes.put(id, new double[] {lat, lon});
                            tags = new HashMap<>();
                        }
                        case "way" -> {
                            id = Long.parseLong(xml.getAttributeValue(null, "id"));
                            tags = new HashMap<>();
                            refs = new ArrayList<>();
                        }
                        case "nd" -> {
                            if (refs != null) {
                                refs.add(Long.parseLong(xml.getAttributeValue(null, "ref")));
                            }
                        }
                        case "tag" -> {
                            if (tags != null) {
                                tags.put(xml.getAttributeValue(null, "k"), xml.getAttributeValue(null, "v"));
                            }
                        }
                        default -> { }
                    }
                } else if (event == XMLStreamConstants.END_ELEMENT) {
                    switch (xml.getLocalName()) {
                        case "node" -> {
                            if (tags != null && !tags.isEmpty()) {
                                points.put(id, new OsmData.Point(id, lat, lon, tags));
                            } else {
                                points.remove(id);
                            }
                            tags = null;
                        }
                        case "way" -> {
                            if (refs != null) {
                                ways.add(new OsmData.Way(id, refs, tags));
                            }
                            tags = null;
                            refs = null;
                        }
                        default -> { }
                    }
                }
            }
            xml.close();
        } catch (XMLStreamException | NumberFormatException | NullPointerException e) {
            throw new IOException("This is not a valid OSM XML file: " + e.getMessage(), e);
        }
        return new OsmData(nodes, ways, new ArrayList<>(points.values()));
    }
}
