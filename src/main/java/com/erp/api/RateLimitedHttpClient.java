package com.erp.api;

import com.erp.core.ApiException;
import com.erp.core.HttpFetcher;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * The only class that talks to the internet. It applies the rules of the
 * OpenStreetMap services to every call:
 *
 *  - a User-Agent header that says who we are;
 *  - at most one request per second to the same server;
 *  - every answer is stored on disk, and a stored answer is returned without any request;
 *  - a failure becomes an ApiException with a message a user can understand.
 *
 * The method is synchronized: requests go out one at a time, which makes the
 * "one per second" rule easy to guarantee even when the map and a search work together.
 */
public final class RateLimitedHttpClient implements HttpFetcher {

    public static final String DEFAULT_USER_AGENT =
            "EmergencyRoutePlanner/1.0 (university project; https://github.com/yasserJarboua/Emergency-Route-Planner-on-OpenStreetMap)";

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();
    private final String userAgent;
    private final DiskCache cache;
    private final long minIntervalMillis;
    private final Map<String, Long> lastRequestAt = new HashMap<>();   // server -> time of its last request

    public RateLimitedHttpClient(String userAgent, DiskCache cache) {
        this(userAgent, cache, Duration.ofSeconds(1));
    }

    public RateLimitedHttpClient(String userAgent, DiskCache cache, Duration minInterval) {
        this.userAgent = userAgent;
        this.cache = cache;
        this.minIntervalMillis = minInterval.toMillis();
    }

    @Override
    public byte[] get(URI uri) throws ApiException {
        return fetch("GET", uri, null);
    }

    @Override
    public byte[] postForm(URI uri, String formBody) throws ApiException {
        return fetch("POST", uri, formBody);
    }

    private synchronized byte[] fetch(String method, URI uri, String body) throws ApiException {
        String key = method + " " + uri + "\n" + (body == null ? "" : body);
        Optional<byte[]> cached = cache.read(key);
        if (cached.isPresent()) {
            return cached.get();
        }

        waitForTurn(uri.getHost());

        HttpRequest.Builder request = HttpRequest.newBuilder(uri)
                .timeout(Duration.ofSeconds(180))
                .header("User-Agent", userAgent);
        if (body == null) {
            request.GET();
        } else {
            request.header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(body));
        }

        HttpResponse<byte[]> response;
        try {
            response = http.send(request.build(), HttpResponse.BodyHandlers.ofByteArray());
        } catch (IOException e) {
            throw new ApiException("Cannot reach " + uri.getHost()
                    + ". Check the internet connection, or work offline with an area already downloaded.", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ApiException("The request to " + uri.getHost() + " was interrupted.", e);
        }

        int status = response.statusCode();
        if (status == 429) {
            throw new ApiException(uri.getHost() + " says we are sending too many requests (429). "
                    + "Wait a minute and try again.", status);
        }
        if (status >= 400) {
            throw new ApiException(uri.getHost() + " answered with error " + status + ". Try again later.", status);
        }
        try {
            cache.write(key, response.body());
        } catch (IOException e) {
            // The answer is good; failing to cache it only means one more download later.
        }
        return response.body();
    }

    /** Sleeps until one interval has passed since the last request to this server. */
    private void waitForTurn(String host) throws ApiException {
        Long last = lastRequestAt.get(host);
        if (last != null) {
            long wait = last + minIntervalMillis - System.currentTimeMillis();
            if (wait > 0) {
                try {
                    Thread.sleep(wait);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new ApiException("The request to " + host + " was interrupted.", e);
                }
            }
        }
        lastRequestAt.put(host, System.currentTimeMillis());
    }
}
