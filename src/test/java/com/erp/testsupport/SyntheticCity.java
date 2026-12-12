package com.erp.testsupport;

import java.util.Locale;
import java.util.Random;

/**
 * Writes the OSM XML of an invented city: a slightly irregular grid with one-way
 * streets, different road types, a disconnected island, hospitals, ambulance
 * stations and district names.
 *
 * It goes through the real parser and graph builder, so tests can check the whole
 * chain on a few thousand nodes without any download. The same seed always gives
 * the same city.
 */
public final class SyntheticCity {

    private SyntheticCity() {}

    public static final double LAT0 = 33.5700;
    public static final double LON0 = -7.6500;
    private static final double ROW = 0.0010;   // about 111 m
    private static final double COL = 0.0012;   // about 111 m

    public static String osmXml(int size, long seed) {
        Random random = new Random(seed);
        StringBuilder xml = new StringBuilder("<?xml version='1.0' encoding='UTF-8'?>\n<osm version='0.6'>\n");

        // Crossings: node id = 1 + row * size + column
        for (int r = 0; r < size; r++) {
            for (int c = 0; c < size; c++) {
                double lat = LAT0 + r * ROW + (random.nextDouble() - 0.5) * 0.0003;
                double lon = LON0 + c * COL + (random.nextDouble() - 0.5) * 0.0003;
                node(xml, 1 + r * size + c, lat, lon);
            }
        }
        // An island of three nodes that no street connects to the city.
        long island = 900_000;
        node(xml, island, LAT0 - 0.01, LON0 - 0.01);
        node(xml, island + 1, LAT0 - 0.01, LON0 - 0.009);
        node(xml, island + 2, LAT0 - 0.009, LON0 - 0.009);

        // Points of interest.
        tagged(xml, 800_001, LAT0 + 0.2 * size * ROW, LON0 + 0.2 * size * COL,
                "amenity", "hospital", "Hopital Nord");
        tagged(xml, 800_002, LAT0 + 0.8 * size * ROW, LON0 + 0.7 * size * COL,
                "amenity", "hospital", "Clinique Sud");
        tagged(xml, 800_011, LAT0 + 0.1 * size * ROW, LON0 + 0.8 * size * COL,
                "emergency", "ambulance_station", "Station Est");
        tagged(xml, 800_012, LAT0 + 0.5 * size * ROW, LON0 + 0.1 * size * COL,
                "emergency", "ambulance_station", "Station Ouest");
        tagged(xml, 800_013, LAT0 + 0.9 * size * ROW, LON0 + 0.5 * size * COL,
                "emergency", "ambulance_station", "Station Centre");
        tagged(xml, 800_021, LAT0 + 0.25 * size * ROW, LON0 + 0.25 * size * COL, "place", "suburb", "Maarif");
        tagged(xml, 800_022, LAT0 + 0.25 * size * ROW, LON0 + 0.75 * size * COL, "place", "suburb", "Gauthier");
        tagged(xml, 800_023, LAT0 + 0.75 * size * ROW, LON0 + 0.25 * size * COL, "place", "suburb", "Bourgogne");
        tagged(xml, 800_024, LAT0 + 0.75 * size * ROW, LON0 + 0.75 * size * COL, "place", "suburb", "Racine");

        // A hospital drawn as a building outline (four own points).
        node(xml, 810_001, LAT0 + 0.5 * size * ROW, LON0 + 0.5 * size * COL);
        node(xml, 810_002, LAT0 + 0.5 * size * ROW + 0.0002, LON0 + 0.5 * size * COL);
        node(xml, 810_003, LAT0 + 0.5 * size * ROW + 0.0002, LON0 + 0.5 * size * COL + 0.0002);
        node(xml, 810_004, LAT0 + 0.5 * size * ROW, LON0 + 0.5 * size * COL + 0.0002);

        String[] types = {"residential", "residential", "tertiary", "secondary", "primary"};
        long wayId = 1;
        // Horizontal streets: one in four is one-way, alternately east and west.
        for (int r = 0; r < size; r++) {
            xml.append("  <way id='").append(wayId++).append("'>\n");
            for (int c = 0; c < size; c++) {
                xml.append("    <nd ref='").append(1 + r * size + c).append("'/>\n");
            }
            tag(xml, "highway", types[random.nextInt(types.length)]);
            tag(xml, "name", "Rue " + r);
            if (r % 4 == 1) {
                tag(xml, "oneway", r % 8 == 1 ? "yes" : "-1");
            }
            xml.append("  </way>\n");
        }
        // Vertical streets: always two-way; some carry an explicit speed limit.
        for (int c = 0; c < size; c++) {
            xml.append("  <way id='").append(wayId++).append("'>\n");
            for (int r = 0; r < size; r++) {
                xml.append("    <nd ref='").append(1 + r * size + c).append("'/>\n");
            }
            tag(xml, "highway", types[random.nextInt(types.length)]);
            tag(xml, "name", "Avenue " + c);
            if (c % 5 == 0) {
                tag(xml, "maxspeed", "60");
            }
            xml.append("  </way>\n");
        }
        // The island street, a footpath (not drivable) and the hospital building.
        xml.append("  <way id='").append(wayId++).append("'><nd ref='900000'/><nd ref='900001'/><nd ref='900002'/>")
                .append("<tag k='highway' v='residential'/><tag k='name' v='Rue Perdue'/></way>\n");
        xml.append("  <way id='").append(wayId++).append("'><nd ref='1'/><nd ref='").append(2 + size)
                .append("'/><tag k='highway' v='footway'/></way>\n");
        xml.append("  <way id='").append(wayId).append("'><nd ref='810001'/><nd ref='810002'/><nd ref='810003'/>")
                .append("<nd ref='810004'/><nd ref='810001'/><tag k='amenity' v='hospital'/>")
                .append("<tag k='name' v='Hopital Central'/></way>\n");
        return xml.append("</osm>\n").toString();
    }

    private static void node(StringBuilder xml, long id, double lat, double lon) {
        xml.append(String.format(Locale.ROOT, "  <node id='%d' lat='%.7f' lon='%.7f'/>%n", id, lat, lon));
    }

    private static void tagged(StringBuilder xml, long id, double lat, double lon,
                               String key, String value, String name) {
        xml.append(String.format(Locale.ROOT, "  <node id='%d' lat='%.7f' lon='%.7f'>", id, lat, lon))
                .append("<tag k='").append(key).append("' v='").append(value).append("'/>")
                .append("<tag k='name' v='").append(name).append("'/></node>\n");
    }

    private static void tag(StringBuilder xml, String key, String value) {
        xml.append("    <tag k='").append(key).append("' v='").append(value).append("'/>\n");
    }
}
