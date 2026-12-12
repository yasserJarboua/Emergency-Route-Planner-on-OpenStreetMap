package com.erp.core;

import java.net.URI;
import java.util.function.Predicate;

/**
 * The only door to the internet. Implemented by api.RateLimitedHttpClient (P1).
 *
 * The implementation guarantees, for every call:
 *  - an identifying User-Agent header;
 *  - at most one request per second to the same host;
 *  - answers are cached on disk, and a cached answer is returned without any request;
 *  - a failure (status 4xx/5xx, timeout, no network) becomes an {@link ApiException}.
 *
 * OverpassClient, TileLoader and NominatimClient receive an HttpFetcher in their
 * constructor, so tests can point them at the local fake server.
 */
public interface HttpFetcher {

    /** GET (tiles, Nominatim). */
    byte[] get(URI uri) throws ApiException;

    /** POST with an application/x-www-form-urlencoded body (Overpass queries). */
    byte[] postForm(URI uri, String formBody) throws ApiException;

    default byte[] postForm(URI uri, String formBody, Predicate<byte[]> cacheable) throws ApiException {
        return postForm(uri, formBody);
    }
}
