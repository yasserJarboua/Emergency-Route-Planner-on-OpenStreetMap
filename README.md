# Emergency Route Planner on OpenStreetMap

A JavaFX desktop app for an ambulance dispatch centre. It downloads the real streets of a city from OpenStreetMap, then helps the dispatcher send the fastest free ambulance to an incident, route it to the nearest hospital, and re-route it when a street is closed or traffic slows down. It also has a teaching mode that animates Dijkstra and A* on the real map.

![How the app works](docs/how-it-works.png)

## What you need

- **JDK 17 or newer.** Check with `java -version`.
- **Maven 3.9 or newer.** Check with `mvn -v`. If you use IntelliJ IDEA you can skip this, it comes with Maven.
- Internet only to download a new city, search an address and get the background map. The sample district in `data/` works without it.

You don't need to install JavaFX or SQLite. Maven downloads both.

## Run it

### From a terminal

```sh
git clone https://github.com/yasserJarboua/Emergency-Route-Planner-on-OpenStreetMap.git
cd Emergency-Route-Planner-on-OpenStreetMap
mvn javafx:run
```

The first run takes a minute or two while Maven downloads the dependencies. After that it starts in a few seconds.

### From IntelliJ IDEA

1. **File → Open** and pick the project folder. Wait until the Maven import finishes.
2. Open `src/main/java/com/erp/Launcher.java` and click the green arrow next to `main`.

Run `Launcher`, not `App`. Starting `App` directly from the IDE fails with "JavaFX runtime components are missing". You can also double-click **Plugins → javafx → javafx:run** in the Maven tool window.

### With an installer

The pipeline puts a Windows `.msi`, a macOS `.dmg` and a Linux `.deb` on the **latest** pre-release of the GitHub repository every time `main` is built. Install the one for your system and start "Emergency Route Planner" like any other program. No JDK or Maven needed.

To build an installer yourself, run the script for your system from the project folder: `packaging/jpackage-windows.ps1`, `packaging/jpackage-mac.sh` or `packaging/jpackage-linux.sh`. They need a JDK that includes `jpackage`, and the Windows one also needs the WiX Toolset. The installer ends up in `target/installer/`.

## A first tour (5 minutes)

**1. Open a city.** The app opens on the **City map** tab.
- Quickest: press **Import an OSM file (sample district)...** and choose `data/district.osm`.
- Or move the map to a district, zoom in until it fills the map (about 10 km across at most), type a name such as `Maarif` and press **Download the visible area**.

Roads appear with hospitals (**H**) and ambulance stations (**S**). The city is saved, so next time the app reopens it by itself. Other saved cities are in the list: pick one and press **Load selected**.

**2. Send an ambulance.** Under **Map click**, keep **Report an incident** selected and click somewhere on the map. You can also type an address in **Incident address**, press **Search** and click a result. The panel shows which ambulance goes, when it arrives, the route to the patient and then to the hospital, and the turn-by-turn directions. Use **+1 min** and **+10 min** on the simulated clock to see the ambulance become free again.

**3. Close a street.** Select **Close or reopen a street** and click a street on the route. The new route is drawn next to the old one, with the new arrival time. **Rush hour** slows down everything within 500 m of where you click. **Undo the last change** takes back your last action. In **Scenarios** you can save the current closures, load them again later, or clear them all.

**4. Check coverage.** **Show 8-minute coverage** colours every street a station reaches within 8 minutes. **Where should the next station go?** marks the best spot for a new one.

**5. Compare algorithms.** In the **Algorithm visualiser** tab, click a start point and then a destination. Dijkstra runs on the left and A* on the right; use **Play**, **Pause**, **Step** and the **Speed** slider. Under **Compare with** you can switch the right side to **ALT (A\*, landmarks)**.

**6. Look at the reports.** The **Reports** tab shows the average response time per district and per hour of the day, based on the calls you made.

## Where the data goes

Everything is kept in `~/.emergency-route-planner/` (on Windows, `C:\Users\<you>\.emergency-route-planner\`):

- `erp.db`: the SQLite database with the saved cities, calls and scenarios;
- `cache/`: answers from OpenStreetMap and the map pictures already downloaded.

Delete the folder to start from scratch. To use another folder, add `-Derp.dataDir=<folder>` to the VM options of the IntelliJ run configuration.

## If something goes wrong

| What you see | What to do |
|---|---|
| "JavaFX runtime components are missing" | Start `Launcher` or use `mvn javafx:run`, not `App`. |
| "This area is too large" | Zoom in until the map shows a single district, then download again. |
| "...sending too many requests (429)" | The OpenStreetMap servers want a pause. Wait a minute and try again. |
| No background map, but the roads are drawn | You are offline and those map pictures are not cached yet. Routing still works. |
| `mvn` is not recognised | Install Maven, or run the app from IntelliJ as described above. |

## Tests

```sh
mvn verify
```

This runs all 353 tests without a screen and without internet (the web APIs are replaced by a local fake server). It also fails if coverage falls below the limits in [docs/metrics.md](docs/metrics.md). For the static analysis rules, run `mvn compile pmd:check`. The [test plan](docs/test-plan.md) lists what each test checks.

## How it is built

- Java 17, JavaFX 17, SQLite through plain JDBC, Maven. One module, with one package per feature (`algo`, `api`, `db`, `dispatch`, `osm`, `overlay`, `coverage`, `ui`) and the shared interfaces in `core`.
- The map is drawn by us on a JavaFX `Canvas` from 256 × 256 OpenStreetMap tiles. The OSM XML is read with StAX, and every path-finding algorithm (BFS, Dijkstra, A*, bidirectional Dijkstra, multi-source Dijkstra, ALT) is our own code.
- All web requests go through one client that sends an identifying User-Agent, makes at most one request per second to each server and caches the answers on disk.

**ALT (extra credit).** We pick 8 landmarks spread over the area and store the travel time from and to each of them. A* then uses the triangle inequality on those times as a lower bound, together with the straight-line bound. Closures and slowdowns only make roads slower, so the bounds stay valid in every scenario. On the 200 test trips of the sample district, Dijkstra visits 75 358 nodes, A* 38 144 and ALT 14 021, all with the same travel times.

**Pipeline.** `azure-pipelines.yml` runs on every push and pull request:

1. **Build** compiles everything.
2. **Test** runs `mvn verify` and publishes the test results, the coverage and any visual differences.
3. **Quality** runs PMD, replays the reference trips in `data/reference-trips.csv`, and fails if an A* query takes longer than 50 ms.
4. **Package** builds the three installers with jpackage, on `main` and on `v*` tags.
5. **Deploy** puts the installers and the sample district on GitHub: on the tag's release for `v*` tags, and on the `latest` pre-release for `main`.

Deploy needs a `github-erp` service connection in Azure DevOps, and the `latest` release must be created once by hand.

More detail is in the docs:
- [architecture](docs/architecture.md), with the C4 and UML diagrams;
- [use cases](docs/use-cases.md) and [acceptance scenarios](docs/acceptance-scenarios.md);
- [design decisions](docs/adr/README.md) and [contracts](docs/contracts.md);
- [API usage](docs/api-usage.md);
- [test plan](docs/test-plan.md) and [metrics](docs/metrics.md).

Map data © OpenStreetMap contributors, under the ODbL. See [data/README.md](data/README.md) for where the sample district comes from.
