# Use of the OpenStreetMap services

All calls go through `api/RateLimitedHttpClient` (`java.net.http.HttpClient`). No other class opens a connection.

| Rule | How it is applied | Test |
|---|---|---|
| Identifying User-Agent | Header on every request, from `RateLimitedHttpClient.DEFAULT_USER_AGENT` | `sendsTheIdentifyingUserAgent` |
| At most one request per second | Per server; `waitForTurn` sleeps until one second has passed since the last request | `atMostOneRequestPerSecond` |
| Results cached on disk | `DiskCache`: one file per request in `~/.emergency-route-planner/cache/`, named by the SHA-256 of method + URL + body | `cachedAnswerIsReusedWithoutANewRequest` |
| Errors reported clearly | Status 4xx/5xx, 429 and network failures become an `ApiException` with a message for the user, shown in the red banner | `serverErrorIsReportedClearlyAndNotCached` |
| Attribution visible | `AttributionLayer` writes "© OpenStreetMap contributors" on every map | `roadsAndAttributionAreDrawnWithoutError` |

The default User-Agent identifies this project with its repository URL. Keep that URL or a valid contact address when changing deployments.

## Overpass (roads, hospitals, stations, districts)

`POST https://overpass-api.de/api/interpreter` with the form field `data=` holding this query (S, W, N, E = the rectangle):

```
[out:xml][timeout:90];(
  way["highway"](S,W,N,E);
  node["amenity"="hospital"](S,W,N,E);
  way["amenity"="hospital"](S,W,N,E);
  node["emergency"="ambulance_station"](S,W,N,E);
  way["emergency"="ambulance_station"](S,W,N,E);
  node["place"~"suburb|neighbourhood|quarter"](S,W,N,E);
);(._;>;);out body;
```

The screen refuses rectangles larger than about 0.12 degrees per side.

## Nominatim (P2 address-search integration)

`GET https://nominatim.openstreetmap.org/search?format=json&limit=5&q=ADDRESS&viewbox=W,N,E,S&bounded=1`

This client is part of the remaining P2 UI integration. The viewbox limits answers to the loaded area. Only `lat`, `lon` and `display_name` are read.

## Tiles (map background)

`GET https://tile.openstreetmap.org/{z}/{x}/{y}.png`, 256 × 256 pixels, Web Mercator. Tiles load in the background at one per second, then come from the disk cache.

## Tests

`testsupport/FakeServer` (`com.sun.net.httpserver`) plays each service on `127.0.0.1`. It records every request and answers with the status and body set by the test. No test calls the real APIs.
