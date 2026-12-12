# Acceptance scenarios

## P1: download, display, save and reopen a district

1. Run `mvn javafx:run`.
2. In City map, import `data/district.osm`, or zoom to a district and download the visible area.
3. Check that the status reports roads, hospitals and stations; roads and H/S markers should be visible, with OpenStreetMap attribution.
4. Close and reopen the application. The latest stored area should reload from SQLite.
5. With the map services unavailable, use Load selected. Vector roads and POIs should still appear; missing uncached background tiles can show an error banner.
6. Delete a selected stored area and confirm it disappears from the list.

Automated checks:

- `AreaDownloadServiceTest`: downloads, file imports, errors, deletion, storage failure cleanup, and compatibility with the original constructor/API.
- `AcceptanceScenariosTest`: real district, fake Overpass, real SQLite, then database reopen with HTTP forbidden.
- `AppStartupTest`: isolated application storage, actual headless city screen, automatic offline reload and visible hospital pixels.
- `MapViewTest`: canvas sizing, draw order, attribution and geographic map clicks.

## Algorithm comparison

Open Algorithm visualiser and click a start and a goal. Play, pause, step and change playback speed. Dijkstra and A* report the same fastest travel time. `EquivalenceOn200PairsTest` compares Dijkstra, A* and bidirectional Dijkstra on 200 fixed-seed trips, normally and with closures/slowdowns.

## Remaining team scenarios

P2 owns the dispatcher/address-search screen and integration with the existing dispatch engine, fleet and directions. P3 owns the live closure/slowdown/coverage controls and release packaging. Their remaining UI work is not presented as completed by the city entry point.
