package com.erp.osm;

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

    public static RoadType fromHighwayTag(String highway) {
        if (highway == null) {
            return null;
        }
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
