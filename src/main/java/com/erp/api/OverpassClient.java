package com.erp.api;

import com.erp.core.ApiException;
import com.erp.core.HttpFetcher;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * Downloads the roads, hospitals, ambulance stations and district names of a
 * rectangle from the Overpass API, as OSM XML.
 */
public final class OverpassClient {

    public static final URI DEFAULT_ENDPOINT = URI.create("https://overpass-api.de/api/interpreter");

    private final HttpFetcher http;
    private final URI endpoint;

    public OverpassClient(HttpFetcher http, URI endpoint) {
        this.http = http;
        this.endpoint = endpoint;
    }

    public byte[] downloadArea(double minLat, double minLon, double maxLat, double maxLon) throws ApiException {
        String body = "data=" + URLEncoder.encode(query(minLat, minLon, maxLat, maxLon), StandardCharsets.UTF_8);
        return http.postForm(endpoint, body);
    }

    /**
     * The request, written in Overpass QL.
     * "(south,west,north,east)" is the rectangle. "(._;>;)" adds the points of the
     * ways that were found, and "out body" prints everything with its tags.
     */
    public static String query(double minLat, double minLon, double maxLat, double maxLon) {
        String box = String.format(Locale.ROOT, "(%.6f,%.6f,%.6f,%.6f)", minLat, minLon, maxLat, maxLon);
        return "[out:xml][timeout:90];("
                + "way[\"highway\"]" + box + ";"
                + "node[\"amenity\"=\"hospital\"]" + box + ";"
                + "way[\"amenity\"=\"hospital\"]" + box + ";"
                + "node[\"emergency\"=\"ambulance_station\"]" + box + ";"
                + "way[\"emergency\"=\"ambulance_station\"]" + box + ";"
                + "node[\"place\"~\"suburb|neighbourhood|quarter\"]" + box + ";"
                + ");(._;>;);out body;";
    }
}
