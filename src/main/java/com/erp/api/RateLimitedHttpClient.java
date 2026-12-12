package com.erp.api;

import com.erp.core.ApiException;
import com.erp.core.HttpFetcher;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;

public final class RateLimitedHttpClient implements HttpFetcher {

    public static final String DEFAULT_USER_AGENT =
            "EmergencyRoutePlanner/1.0 (university project; https://github.com/yasserJarboua/Emergency-Route-Planner-on-OpenStreetMap)";

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();
    private final String userAgent;
    private final DiskCache cache;
    private final long minIntervalNanos;
    private final Map<String, Object> hostLocks = new ConcurrentHashMap<>();
    private final Map<String, Long> lastRequestNanos = new ConcurrentHashMap<>();

    public RateLimitedHttpClient(String userAgent, DiskCache cache) {
        this(userAgent, cache, Duration.ofSeconds(1));
    }

    public RateLimitedHttpClient(String userAgent, DiskCache cache, Duration minInterval) {
        this.userAgent = userAgent;
        this.cache = cache;
        this.minIntervalNanos = minInterval.toNanos();
    }

    @Override
    public byte[] get(URI uri) throws ApiException {
        return fetch("GET", uri, null, body -> true);
    }

    @Override
    public byte[] postForm(URI uri, String formBody) throws ApiException {
        return fetch("POST", uri, formBody, body -> true);
    }

    @Override
    public byte[] postForm(URI uri, String formBody, Predicate<byte[]> cacheable) throws ApiException {
        return fetch("POST", uri, formBody, cacheable);
    }

    private byte[] fetch(String method, URI uri, String body, Predicate<byte[]> cacheable) throws ApiException {
        String key = method + " " + uri + "\n" + (body == null ? "" : body);
        Optional<byte[]> cached = cache.read(key);
        if (cached.isPresent()) {
            return cached.get();
        }

        synchronized (hostLocks.computeIfAbsent(String.valueOf(uri.getHost()), host -> new Object())) {
            cached = cache.read(key);
            if (cached.isPresent()) {
                return cached.get();
            }

            waitForTurn(String.valueOf(uri.getHost()));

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
            if (cacheable.test(response.body())) {
                try {
                    cache.write(key, response.body());
                } catch (IOException ignored) {
                }
            }
            return response.body();
        }
    }

    private void waitForTurn(String host) throws ApiException {
        Long last = lastRequestNanos.get(host);
        if (last != null) {
            long wait = last + minIntervalNanos - System.nanoTime();
            if (wait > 0) {
                try {
                    TimeUnit.NANOSECONDS.sleep(wait);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new ApiException("The request to " + host + " was interrupted.", e);
                }
            }
        }
        lastRequestNanos.put(host, System.nanoTime());
    }
}
