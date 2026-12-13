package com.erp.osm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class SpeedDefaultsTest {
    private static final double RESIDENTIAL = 30.0;

    @ParameterizedTest(name = "maxspeed \"{0}\" gives {1} km/h")
    @CsvSource({
            "50, 50.0",
            "50 km/h, 50.0",
            "'  60  ', 60.0",
            "0.5, 0.5",
            "1, 1.0",
            "30 mph, 48.28032",
            "30 MPH, 48.28032",
            "FR:50, 50.0",
            "50;30, 50.0"
    })
    void aPositiveNumberInTheTagIsTheSpeed(String maxspeed, double expectedKmh) {
        assertEquals(expectedKmh, SpeedDefaults.kmh(RoadType.RESIDENTIAL, maxspeed), 1e-6);
    }

    @ParameterizedTest(name = "maxspeed \"{0}\" falls back to the default")
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "0", "0.0", "none", "walk", "signals"})
    void aTagWithoutAPositiveNumberUsesTheDefaultOfTheRoadType(String maxspeed) {
        assertEquals(RESIDENTIAL, SpeedDefaults.kmh(RoadType.RESIDENTIAL, maxspeed), 1e-9);
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(RoadType.class)
    void everyRoadTypeHasAPositiveDefaultSpeed(RoadType type) {
        assertTrue(type.defaultKmh() > 0);
        assertEquals(type.defaultKmh(), SpeedDefaults.kmh(type, null), 1e-9);
    }

    @ParameterizedTest(name = "highway={0} is {1}")
    @CsvSource({
            "motorway, MOTORWAY",
            "motorway_link, MOTORWAY",
            "primary_link, PRIMARY",
            "road, UNCLASSIFIED",
            "unclassified, UNCLASSIFIED",
            "living_street, LIVING_STREET",
            "service, SERVICE"
    })
    void drivableHighwayTagsHaveARoadType(String highway, RoadType expected) {
        assertEquals(expected, RoadType.fromHighwayTag(highway));
    }

    @ParameterizedTest(name = "highway=\"{0}\" is not a road")
    @NullSource
    @ValueSource(strings = {"", "footway", "cycleway", "path", "steps", "_link"})
    void otherHighwayTagsAreNotRoads(String highway) {
        assertNull(RoadType.fromHighwayTag(highway));
    }
}
