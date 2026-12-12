# Emergency Route Planner on OpenStreetMap

Java 17 / JavaFX project for the three-person emergency route planner team.

The application currently provides the city map and the algorithm visualiser. You can download or import an area, see roads, hospitals and stations, save it to SQLite, and reopen it offline. Existing dispatch, coverage and scenario services remain available for their owners to integrate into the application UI.

## Requirements

- JDK 17
- Maven 3.9 or newer
- Internet for new Overpass downloads and uncached background tiles

## Run

```sh
mvn javafx:run
```

On the **City map** tab:

1. Press **Import an OSM file** and choose `data/district.osm` for an offline first run.
2. Alternatively, pan/zoom to a district, enter its name and press **Download the visible area**.
3. Roads, hospitals marked **H**, and stations marked **S** appear on the map.
4. Use **Load selected** to reopen a stored area. The latest stored area also reopens on application startup.
5. Open **Algorithm visualiser**, then click a start and a destination to compare Dijkstra and A*.

The database and HTTP cache are stored in `~/.emergency-route-planner/`. Stored vector roads and POIs work offline. Background pictures are available offline only when already cached; their failure does not prevent the stored graph from loading.

Map data © OpenStreetMap contributors. See [the sample data notes](data/README.md).

## Verify

```sh
mvn verify
```

This runs the complete unit, integration and headless JavaFX test suite. API tests use a local fake server. `AcceptanceScenariosTest` checks the city download/save/offline workflow using the real district and SQLite; `AppStartupTest` launches the actual city screen headlessly and checks that hospitals are painted.

JaCoCo reports are generated at `target/site/jacoco/index.html` and `target/site/jacoco/jacoco.xml`.

## CI and team work

`azure-pipelines.yml` contains BuildAndTest and Quality stages. BuildAndTest runs verification, publishes JUnit results and publishes JaCoCo coverage. The Quality stage is reserved for P2's reference-trip and performance tests; those tests must be supplied by their owner.

See [architecture](docs/architecture.md), [contracts](docs/contracts.md), [API usage](docs/api-usage.md), and [acceptance scenarios](docs/acceptance-scenarios.md).

The CODEOWNERS file is a team template. Replace role placeholders with the actual GitHub handles before requiring Code Owner reviews. Release installers and the remaining dispatch/live screens belong to the remaining team integration work.
