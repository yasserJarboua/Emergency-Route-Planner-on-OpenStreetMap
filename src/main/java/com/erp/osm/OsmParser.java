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
        Elements elements = new Elements();
        try {
            XMLInputFactory factory = XMLInputFactory.newInstance();
            factory.setProperty(XMLInputFactory.SUPPORT_DTD, false);
            factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
            XMLStreamReader xml = factory.createXMLStreamReader(in);
            while (xml.hasNext()) {
                int event = xml.next();
                if (event == XMLStreamConstants.START_ELEMENT) {
                    elements.start(xml);
                } else if (event == XMLStreamConstants.END_ELEMENT) {
                    elements.end(xml.getLocalName());
                }
            }
            xml.close();
        } catch (XMLStreamException | NumberFormatException | NullPointerException e) {
            throw new IOException("This is not a valid OSM XML file: " + e.getMessage(), e);
        }
        return elements.data();
    }

    private static final class Elements {
        private final Map<Long, double[]> nodes = new HashMap<>();
        private final List<OsmData.Way> ways = new ArrayList<>();
        private final Map<Long, OsmData.Point> points = new LinkedHashMap<>();
        private long id;
        private double lat;
        private double lon;
        private Map<String, String> tags;
        private List<Long> refs;

        void start(XMLStreamReader xml) {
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
        }

        void end(String element) {
            if ("node".equals(element)) {
                if (tags != null && !tags.isEmpty()) {
                    points.put(id, new OsmData.Point(id, lat, lon, tags));
                } else {
                    points.remove(id);
                }
                tags = null;
            } else if ("way".equals(element)) {
                if (refs != null) {
                    ways.add(new OsmData.Way(id, refs, tags));
                }
                tags = null;
                refs = null;
            }
        }

        OsmData data() {
            return new OsmData(nodes, ways, new ArrayList<>(points.values()));
        }
    }
}
