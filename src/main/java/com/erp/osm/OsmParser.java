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

public final class OsmParser {

    private OsmParser() {}

    public static OsmData parse(InputStream in) throws IOException {
        Map<Long, double[]> nodes = new HashMap<>();
        List<OsmData.Way> ways = new ArrayList<>();
        Map<Long, OsmData.Point> points = new LinkedHashMap<>();

        long id = 0;
        double lat = 0;
        double lon = 0;
        Map<String, String> tags = null;
        List<Long> refs = null;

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
