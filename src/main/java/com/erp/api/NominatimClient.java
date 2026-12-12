package com.erp.api;

import com.erp.core.HttpFetcher;

import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;
import java.io.IOException;
import java.io.StringReader;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public final class NominatimClient {
    public record Place(String displayName, double lat, double lon) {}

    public record Bounds(double minLat, double minLon, double maxLat, double maxLon) {}

    public static final URI DEFAULT_ENDPOINT = URI.create("https://nominatim.openstreetmap.org/search");

    private final HttpFetcher http;
    private final URI endpoint;

    public NominatimClient(HttpFetcher http, URI endpoint) {
        this.http = Objects.requireNonNull(http);
        this.endpoint = Objects.requireNonNull(endpoint);
    }

    public List<Place> search(String address, int limit) throws IOException {
        return search(address, limit, null);
    }

    public List<Place> search(String address, int limit, Bounds bounds) throws IOException {
        if (address == null || address.isBlank()) {
            throw new IllegalArgumentException("Address must not be empty");
        }
        if (limit < 1 || limit > 50) {
            throw new IllegalArgumentException("Limit must be between 1 and 50: " + limit);
        }
        URI uri = searchUri(address.strip(), limit, bounds);
        return parse(new String(http.get(uri), StandardCharsets.UTF_8));
    }

    URI searchUri(String address, int limit, Bounds bounds) {
        StringBuilder query = new StringBuilder("?q=")
                .append(URLEncoder.encode(address, StandardCharsets.UTF_8))
                .append("&format=xml&limit=").append(limit);
        if (bounds != null) {
            query.append("&viewbox=").append(String.format(Locale.ROOT, "%.7f,%.7f,%.7f,%.7f",
                    bounds.minLon(), bounds.maxLat(), bounds.maxLon(), bounds.minLat()))
                    .append("&bounded=1");
        }
        return URI.create(endpoint + query.toString());
    }

    static List<Place> parse(String xmlBody) throws IOException {
        XMLInputFactory factory = XMLInputFactory.newFactory();
        factory.setProperty(XMLInputFactory.SUPPORT_DTD, false);
        factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
        List<Place> places = new ArrayList<>();
        try {
            XMLStreamReader xml = factory.createXMLStreamReader(new StringReader(xmlBody));
            boolean sawRoot = false;
            while (xml.hasNext()) {
                if (xml.next() != XMLStreamConstants.START_ELEMENT) {
                    continue;
                }
                if (xml.getLocalName().equals("searchresults")) {
                    sawRoot = true;
                } else if (xml.getLocalName().equals("place")) {
                    places.add(new Place(xml.getAttributeValue(null, "display_name"),
                            Double.parseDouble(xml.getAttributeValue(null, "lat")),
                            Double.parseDouble(xml.getAttributeValue(null, "lon"))));
                }
            }
            xml.close();
            if (!sawRoot) {
                throw new IOException("Unexpected Nominatim answer: no <searchresults> element");
            }
        } catch (XMLStreamException | NumberFormatException | NullPointerException e) {
            throw new IOException("Could not read the Nominatim answer: " + e.getMessage(), e);
        }
        return List.copyOf(places);
    }
}
