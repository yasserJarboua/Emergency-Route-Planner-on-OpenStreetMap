package com.erp.osm;

/** Chooses the speed of a street: its maxspeed tag when it is usable, else the default of its type. */
public final class SpeedDefaults {

    private SpeedDefaults() {}

    /**
     * @param maxspeed the OSM "maxspeed" tag: "50", "50 km/h", "30 mph", or null
     * @return speed in km/h
     */
    public static double kmh(RoadType type, String maxspeed) {
        if (maxspeed != null) {
            String v = maxspeed.trim().toLowerCase();
            boolean mph = v.endsWith("mph");
            String digits = v.replaceAll("[^0-9.]", "");
            if (!digits.isEmpty()) {
                try {
                    double value = Double.parseDouble(digits);
                    if (value > 0) {
                        return mph ? value * 1.609344 : value;
                    }
                } catch (NumberFormatException e) {
                    // "walk", "signals", "none"...: fall through to the default
                }
            }
        }
        return type.defaultKmh();
    }
}
