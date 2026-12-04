package com.erp.osm;

/**
 * The kinds of road an ambulance can drive on, with the speed used when the
 * street has no maxspeed tag.
 */
public enum RoadType {
    MOTORWAY(90),
    TRUNK(80),
    PRIMARY(60),
    SECONDARY(50),
    TERTIARY(40),
    UNCLASSIFIED(40),
    RESIDENTIAL(30),
    LIVING_STREET(15),
    SERVICE(20);

    private final int defaultKmh;

    RoadType(int defaultKmh) {
        this.defaultKmh = defaultKmh;
    }

    public int defaultKmh() {
        return defaultKmh;
    }

    /**
     * @param highway the value of the OSM "highway" tag
     * @return the road type, or null for something a car cannot use (footway, steps, path...)
     */
    public static RoadType fromHighwayTag(String highway) {
        if (highway == null) {
            return null;
        }
        // "primary_link" is the slip road of a primary road: same type.
        String v = highway.endsWith("_link") ? highway.substring(0, highway.length() - 5) : highway;
        return switch (v) {
            case "motorway" -> MOTORWAY;
            case "trunk" -> TRUNK;
            case "primary" -> PRIMARY;
            case "secondary" -> SECONDARY;
            case "tertiary" -> TERTIARY;
            case "unclassified", "road" -> UNCLASSIFIED;
            case "residential" -> RESIDENTIAL;
            case "living_street" -> LIVING_STREET;
            case "service" -> SERVICE;
            default -> null;
        };
    }
}
