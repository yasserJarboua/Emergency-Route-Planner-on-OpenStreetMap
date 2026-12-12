# Shared contracts

Changes to `core` and `testsupport` should be reviewed with the team.

## Graphs and routes

- Node and edge IDs are dense array indexes. SQLite reload preserves those IDs.
- `RoadGraph` exposes coordinates, outgoing edges and nearest-node lookup. Default `incoming`, `edgeCount` and `maxSpeedMps` helpers keep existing fake graphs compatible; the real graph caches them.
- Edge weights are seconds. `GraphOverlay.cost(edge)` applies closures and speed factors; closures cost positive infinity. Factors in `(0, 1]` slow traffic while keeping the A* heuristic valid.
- `PathFinder.find` returns an empty, zero-second route for identical endpoints and `Route.notFound(visited)` when unreachable. `Route.found()` distinguishes these cases.
- `SearchObserver` receives visits, relaxed edges and frontier changes for recorded playback.

## Current record names

`Station`, `Hospital`, `Ambulance` and `Incident` use the existing `nodeId` accessors. ZIP-derived dependencies use those current names. Dispatch engine, fleet and clock APIs are preserved.

## Area and POI storage

`AreaDao` saves area metadata and its graph, lists saved areas, reloads graphs and deletes areas with cascades.

The original `PoiDao.saveForArea`, `findStations` and `findHospitals` methods remain supported. ZIP-style `saveStations`, `saveHospitals`, `stations` and `hospitals` are compatibility methods. District-name persistence is supplied by `JdbcPoiDao`; a legacy implementation without this capability rejects nonempty place writes explicitly.

`AreaDownloadService` supports both workflows:

- Original `(OsmSource, OsmImporter, AreaStore)` constructor and `getArea(BoundingBox)`, including its existing error kinds and saved-area flag.
- Persisted `(OverpassClient, AreaDao, PoiDao)` constructor and `download`, `importFile`, `load`, `savedAreas`, `delete`. It also supports `getArea` for a stored bounding box.

`LoadedArea` contains area metadata, a graph, hospitals, stations and district names. Stored reloads do not call HTTP.

## HTTP and UI

`HttpFetcher` is injected into clients. API tests use `FakeServer`; application startup tests inject tile bytes and reject attempted Overpass downloads.

`MapLayer.draw(GraphicsContext, Viewport)` is the common drawing contract. Layers preserve the graphics context through MapView's save/restore calls. The projection converts geographic positions to canvas coordinates and back.
