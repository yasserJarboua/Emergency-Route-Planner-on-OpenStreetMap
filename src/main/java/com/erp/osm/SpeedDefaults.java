package com.erp.osm;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class SpeedDefaults {

    private static final Pattern NUMBER = Pattern.compile("\\d+(?:\\.\\d+)?");

    private SpeedDefaults() {}

    public static double kmh(RoadType type, String maxspeed) {
        if (maxspeed != null) {
            String v = maxspeed.trim().toLowerCase(Locale.ROOT);
            Matcher m = NUMBER.matcher(v);
            if (m.find()) {
                double value = Double.parseDouble(m.group());
                if (value > 0) {
                    return v.contains("mph") ? value * 1.609344 : value;
                }
            }
        }
        return type.defaultKmh();
    }
}
