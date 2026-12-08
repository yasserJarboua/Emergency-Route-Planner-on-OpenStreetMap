package com.erp.core;

import java.time.Instant;

/**
 * A downloaded piece of a city (one row of the "areas" table).
 *
 * @param id           database id; 0 before the area has been saved
 * @param name         name shown to the user, for example "Maarif, Casablanca"
 * @param downloadedAt when the data was downloaded from Overpass
 */
public record Area(long id, String name,
                   double minLat, double minLon, double maxLat, double maxLon,
                   Instant downloadedAt) {}
