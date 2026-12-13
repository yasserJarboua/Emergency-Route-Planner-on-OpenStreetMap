# Shared contracts

Changes to `core` and `testsupport` should be reviewed with the team.

## Graphs and routes

- Node and edge IDs are dense array indexes. SQLite reload preserves those IDs.
- `RoadGraph` exposes coordinates, outgoing edges and nearest-node lookup. Default `incoming`, `edgeCount` and `maxSpeedMps` helpers keep existing fake graphs compatible; the real graph caches them.
- Edge weights are seconds. `GraphOverlay.cost(edge)` applies closures and speed factors; closures cost positive infinity. Factors in `(0, 1]` slow traffic while keeping the A* heuristic valid.
- `PathFinder.find` returns an empty, zero-second route for identical endpoints and `Route.notFound(visited)` when unreachable. `Route.found()` distinguishes these cases.
- `SearchObserver` receives visits, relaxed edges and frontier changes for recorded playback.

## Current record names

`Station`, `Hospital`, `Ambulance` and `Incident` use the existing `nodeId` accessors. `IncidentDao.save` returns the id the database assigns.

## Area and POI storage

`Database` is a Singleton for the on-disk SQLite file: `Database.open(file)` returns the one open instance (the same object for the same file, and an error for a different file while it is open), `Database.instance()` returns it from anywhere, and `close()` releases it so the file can be opened again. `Database.inMemory()` creates separate throwaway databases for unit tests.

`AreaDao` saves area metadata and its graph, lists saved areas, reloads graphs and deletes areas with cascades.

`PoiDao` stores stations and hospitals with `saveForArea` and reads them back with `findStations` and `findHospitals`. District-name persistence is supplied by `JdbcPoiDao`; an implementation without this capability rejects nonempty place writes explicitly.

`AreaDownloadService` is built from `(OverpassClient, AreaDao, PoiDao)` and offers `download`, `importFile`, `load`, `savedAreas` and `delete`.

`LoadedArea` contains area metadata, a graph, hospitals, stations and district names. Stored reloads do not call HTTP.

## HTTP and UI

`HttpFetcher` is injected into clients. API tests use `FakeServer`; application startup tests inject tile bytes and reject attempted Overpass downloads.

`MapLayer.draw(GraphicsContext, Viewport)` is the common drawing contract. Layers preserve the graphics context through MapView's save/restore calls. The projection converts geographic positions to canvas coordinates and back.
