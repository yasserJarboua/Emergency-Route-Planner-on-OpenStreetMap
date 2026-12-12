package com.erp.api;

import com.erp.core.ApiException;
import com.erp.core.HttpFetcher;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.regex.Pattern;

public final class OverpassClient {

    public static final URI DEFAULT_ENDPOINT = URI.create("https://overpass-api.de/api/interpreter");

    private static final Pattern RUNTIME_ERROR = Pattern.compile("<remark>[^<]*(error|timed out)[^<]*</remark>");

    private final HttpFetcher http;
    private final URI endpoint;

    public OverpassClient(HttpFetcher http, URI endpoint) {
        this.http = http;
        this.endpoint = endpoint;
    }

    public byte[] downloadArea(double minLat, double minLon, double maxLat, double maxLon) throws ApiException {
        String body = "data=" + URLEncoder.encode(query(minLat, minLon, maxLat, maxLon), StandardCharsets.UTF_8);
        byte[] xml = http.postForm(endpoint, body, OverpassClient::isComplete);
        if (!isComplete(xml)) {
            throw new ApiException("Overpass could not finish the download. "
                    + "Choose a smaller area or try again later.", 504);
        }
        return xml;
    }

    static boolean isComplete(byte[] xml) {
        return !RUNTIME_ERROR.matcher(new String(xml, StandardCharsets.UTF_8)).find();
    }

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
