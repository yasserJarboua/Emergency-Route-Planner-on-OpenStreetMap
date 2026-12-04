package com.erp.geo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class HaversineTest {

    @Test
    void samePointIsZero() {
        assertEquals(0.0, Haversine.meters(33.59, -7.62, 33.59, -7.62), 1e-9);
    }

    @Test
    void oneDegreeOfLatitudeIsAbout111Kilometres() {
        // Known value: 2 * pi * 6371 km / 360 = 111.195 km
        assertEquals(111_195, Haversine.meters(33.0, -7.6, 34.0, -7.6), 1);
    }

    @Test
    void oneDegreeOfLongitudeShrinksWithLatitude() {
        // At latitude 60 degrees, a degree of longitude is half as long as at the equator.
        assertEquals(111_195, Haversine.meters(0, 0, 0, 1), 1);
        assertEquals(111_195 / 2.0, Haversine.meters(60, 0, 60, 1), 20);
    }

    @Test
    void casablancaToRabatIsAbout85Kilometres() {
        // Casablanca centre (33.5731, -7.5898) to Rabat centre (34.0209, -6.8416)
        double meters = Haversine.meters(33.5731, -7.5898, 34.0209, -6.8416);
        assertTrue(meters > 84_000 && meters < 87_000, "got " + meters);
    }

    @Test
    void distanceIsTheSameInBothDirections() {
        assertEquals(Haversine.meters(33.57, -7.59, 34.02, -6.84), Haversine.meters(34.02, -6.84, 33.57, -7.59), 1e-6);
    }

    @Test
    void bearingsOfTheFourDirections() {
        assertEquals(0, Haversine.bearing(33.0, -7.0, 34.0, -7.0), 0.01);     // north
        assertEquals(180, Haversine.bearing(34.0, -7.0, 33.0, -7.0), 0.01);   // south
        assertEquals(90, Haversine.bearing(0, 0, 0, 1), 0.01);                // east
        assertEquals(270, Haversine.bearing(0, 1, 0, 0), 0.01);               // west
    }
}
