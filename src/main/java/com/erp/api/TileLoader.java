package com.erp.api;

import com.erp.core.ApiException;
import com.erp.core.HttpFetcher;
import java.net.URI;

public final class TileLoader {

    public static final String DEFAULT_TEMPLATE = "https://tile.openstreetmap.org/{z}/{x}/{y}.png";

    private final HttpFetcher http;
    private final String template;

    public TileLoader(HttpFetcher http, String template) {
        this.http = http;
        this.template = template;
    }

    public byte[] tile(int zoom, int x, int y) throws ApiException {
        return http.get(url(zoom, x, y));
    }

    URI url(int zoom, int x, int y) {
        return URI.create(template
                .replace("{z}", Integer.toString(zoom))
                .replace("{x}", Integer.toString(x))
                .replace("{y}", Integer.toString(y)));
    }
}
