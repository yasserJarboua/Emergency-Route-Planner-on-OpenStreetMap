package com.erp.core;

/**
 * A named part of the city (OSM place=suburb, neighbourhood or quarter).
 * Used to give each incident a district for the response-time report.
 */
public record Place(String name, double lat, double lon) {}
