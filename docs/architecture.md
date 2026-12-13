# Architecture

One Maven module, Java 17, with feature packages and shared interfaces in `com.erp.core`.

## City flow currently wired in App

`AreaChooserScreen` calls `AreaDownloadService` to fetch Overpass data or import an OSM file. `OsmParser`, `GraphBuilder` and `SccFilter` build the graph; POIs are extracted and snapped before SQLite saves the area and `MapView` displays it.

`App` shows City map, Algorithm visualiser and Reports tabs. Once an area is loaded it builds the simulated clock, fleet, scenario overlay, dispatch engine and dispatch panel. A map click reports an incident, closes a street or adds a rush-hour slowdown, and the side panel draws coverage, suggests a station, and saves or loads scenarios.

| Package | Main responsibility | Team owner |
|---|---|---|
| core | Graph, records, DAO and HTTP contracts | Shared |
| geo | Distance and projection | P1 |
| osm | Parse/build/SCC; hospital and station helpers | P1; P2 for POIs |
| api | HTTP/cache/Overpass/tiles; area orchestration | P1; P3 for area service |
| db | Database, migrations and area graph; POI/scenario DAOs | P1; P2/P3 for feature data |
| algo | BFS/bidirectional; Dijkstra/multi-source; A*, ALT landmarks | P1; P2; P3 |
| ui.map | Projection, canvas, tiles, roads and area chooser | P1 |
| dispatch | Ambulance selection, clock, fleet and directions | P2 |
| coverage / overlay / ui.visualiser | Coverage, scenarios and algorithm playback | P3 |

The ZIP's POI extractor, snapper, DAO and drawing layer are included as dependencies of the city acceptance scenario. Their implementations are adapted to the existing `nodeId` accessors and `PoiDao` contract.

## Threads and storage

JavaFX controls are accessed on the FX thread. `Background` performs imports and downloads on a daemon worker and returns via `Platform.runLater`. Tile loading uses its own daemon worker. Searches run synchronously and the visualiser replays recorded events.

`Database` opens SQLite and applies V001 through V004. `JdbcAreaDao` imports nodes and edges in batches. The POI DAO supports replacing an area's hospital/station lists, including rollback and an existing caller transaction. An import that fails while saving POIs removes its newly created area.

The graph keeps every drivable road point and retains its largest strongly connected component. Closures and slowdowns are overlays and do not modify the stored graph. Duplicate node IDs use their final occurrence for both coordinates and tags, so the sample's repeated test station stays consistent after reload.
