package com.erp.osm;

public final class SpeedDefaults {

    private SpeedDefaults() {}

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
                }
            }
        }
        return type.defaultKmh();
    }
}
