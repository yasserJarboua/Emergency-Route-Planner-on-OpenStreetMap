# Emergency Route Planner on OpenStreetMap

Java 17 / JavaFX project for the three-person emergency route planner team.

You can download or import an area, see roads, hospitals and stations, save it to SQLite and reopen it offline. On the city map you dispatch ambulances by click or address, close streets, add rush-hour slowdowns, draw the 8-minute coverage and get a suggestion for the next station. The algorithm visualiser compares Dijkstra with A* or ALT, and the Reports tab shows response times per district and per hour.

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
5. Open **Algorithm visualiser**, then click a start and a destination to compare Dijkstra and A*. Choose **ALT (A\*, landmarks)** in **Compare with** to see the landmark version, with its landmarks drawn as purple diamonds.

## ALT landmarks (extra credit)

`Landmarks` picks 8 landmarks spread over the area (each new one is the node farthest from those already chosen) and stores the travel time from and to every node. `Alt` runs A* with the triangle-inequality bound taken from those times, combined with the straight-line bound. Closures and slowdowns only make roads slower, so the bounds computed once per area stay valid in every scenario. On the 200 test trips of the sample district Dijkstra visits 75 358 nodes, A* 38 144 and ALT 14 021, with the same travel times.

The database and HTTP cache are stored in `~/.emergency-route-planner/`. Stored vector roads and POIs work offline. Background pictures are available offline only when already cached; their failure does not prevent the stored graph from loading.

Map data © OpenStreetMap contributors. See [the sample data notes](data/README.md).

## Verify

```sh
mvn verify
```

This runs the complete unit, integration and headless JavaFX test suite. API tests use a local fake server. `AcceptanceScenariosTest` checks the city download/save/offline workflow and the dispatch-to-an-address and street-closure scenarios using the real district and SQLite; `AppStartupTest` launches the actual application headlessly, checks that hospitals are painted, and dispatches an ambulance, closes a street and reads the report from the city screen.

JaCoCo reports are generated at `target/site/jacoco/index.html` and `target/site/jacoco/jacoco.xml`.

## CI and team work

`azure-pipelines.yml` runs on every push and pull request, in five stages:

- **Build** compiles the application and the tests.
- **Test** runs `mvn verify` (unit, acceptance and headless visual tests), publishes the JUnit results with `PublishTestResults` and the JaCoCo coverage with `PublishCodeCoverageResults`, and publishes `target/visual-diff/` as a pipeline artifact when a snapshot differs.
- **Quality** replays the reference trips in `data/reference-trips.csv` with Dijkstra, A*, bidirectional Dijkstra and ALT, and fails when an A* query on the district takes longer than 50 ms.
- **Package** (on `main` and `v*` tags) builds the `.deb`, `.dmg` and `.msi` installers with jpackage on Ubuntu, macOS and Windows agents.
- **Deploy** (on `main` and `v*` tags) attaches the installers and the sample district to a GitHub Release: the release of the tag for `v*` tags, and the `latest` pre-release for `main`. The `latest` release must be created once by hand on GitHub, because the pipeline edits it.

The Deploy stage uses the `github-erp` GitHub service connection, which must exist in the Azure DevOps project.

See [architecture](docs/architecture.md), [contracts](docs/contracts.md), [API usage](docs/api-usage.md), and [acceptance scenarios](docs/acceptance-scenarios.md).

The CODEOWNERS file is a team template. Replace role placeholders with the actual GitHub handles before requiring Code Owner reviews.