# Developing RONE

## Layout

| Module | What it is |
|---|---|
| `rone-plugin-api` | The contract between RONE and its plugins: `SearchPlugin`, `SearchExtension` (adds a menu; `searchItem` and `speciesMenu` build the usual items), `Search` (runs a lookup, returns rows), `Selection`, `Species` (human, mouse, rat, with each service's name for them) and `WebClient` (HTTP GET and POST with timeouts and retries). Its test jar has `StubServer` and `MenuProbe` for plugin tests |
| `plugins/*-search` | The nine PF4J plugins: Reactome, TargetMine, InterMine, Ensembl, UniProt, g:Profiler, STRING, NCBI, Percellome. Each builds `<plugin-id>-<version>.jar` with the PF4J manifest entries |
| `rone-app` | The application, shaded into `RONE-<version>.jar` with every dependency. Main class `rone.ui.MainWindow`; headless check `rone.app.SelfTest` |
| `rone-gadget` | Assembles the Garuda gadget: `target/619b7ead-7275-41f3-b130-604bdb743946.zip` and `target/gadget/` |
| `lib/maven-repo` | Jars that aren't on Maven Central (GarudaSDK 2.0 and its pipeline plugin), in Maven repository layout |
| `doc/live-fixtures` | Complete responses recorded from every live service; the `*LiveResponseTest` suites parse them |
| `tools/livecheck` | `LiveCheck`, which runs every plugin search against the live services (`./build.sh livecheck`) |
| `examples/` | Small sample tables used in the README |
| `data/` | Larger sample data from version 1 (Percellome, SHOE, gene lists) |

Inside `rone-app`:

- `rone.filemanager`: `Database` (HSQLDB in memory; tables, inserts and the seven joins), `DelimitedText` (CSV/TSV parser), `FileManager`, `ImportSettings` (`config.txt`), `AppPaths` (where config, plugins and temp files live; override with `-Drone.home=`).
- `rone.garuda`: `GarudaHandler` wraps GarudaSDK 2.0. `IncomingDataImporter` decides how a received file becomes a table, and has no Swing or SDK dependencies.
- `rone.ui`: `MainWindow`, `DatabaseTabbedPane` (tabs, background loading, sorting, selection), `TableJoinDialog`, `ErrorDialog`.

## Java versions

Production code is compiled with `--release 8`, because Garuda 1.4 installs Java 8 and gadgets
start with the `javaw` on the PATH. Tests are compiled for Java 17, because JUnit 6 and
AssertJ Swing need it. So:

- Build with JDK 17 or newer.
- Don't use APIs newer than Java 8 in `src/main` (`String.isBlank`, `List.of`, records, `var` and so on). `--release 8` makes the compiler reject them, and `SelfTestTest.everyMainClassTargetsJava8` checks every class file.
- After changing the release level, run `mvn clean`. Incremental builds keep stale class files.
- HSQLDB uses its `jdk8` classifier. The default HSQLDB jar needs Java 11.

## Tests

`./build.sh` runs everything. Useful subsets:

```
mvn -pl rone-app -am test -Dtest=DatabaseTest            # one class (-am builds what it needs)
mvn -pl plugins/reactome-search -am test
xvfb-run -a mvn -pl rone-app -am test -Dtest='*UiTest'   # the UI tests, on Linux without a display
```

| Suite | Covers |
|---|---|
| `DatabaseTest`, `DelimitedTextTest`, `TableDataTest`, `ImportSettingsTest`, `FileManagerTest`, `AppPathsTest`, `CellComparatorTest` | The data layer |
| `IncomingDataImporterTest`, `GarudaHandlerTest` | Receiving data, without the network |
| `GarudaHandlerIntegrationTest` | The real GarudaSDK 2.0 against `FakeGarudaCore`, a stand-in core on `localhost:9000` that speaks the SDK's JSON-lines protocol (activation, receiving data, discovery, sending, disconnects). Skipped if port 9000 is taken, for example by a running Garuda |
| `MainWindowUiTest`, `TableJoinDialogUiTest`, `MainWindowSmokeUiTest` | The real windows, driven by AssertJ Swing with mouse and keyboard. Skipped when there is no display |
| `*SearchTest` (plugins) | Each plugin against a local HTTP stub: URLs, paging, retries, errors, parsing |
| `*LiveResponseTest` (plugins) | Each parser against the complete recorded live responses |
| `SelfTestTest` | The self-test, and that every class targets Java 8 |
| `ManualScreenshots` | Not a test: it produces the README's pictures (`./build.sh screenshots`). It replays the recorded responses through a local stub and uses `FakeGarudaCore` for the Garuda steps |

Join dialog buttons are pressed with `doClick()` on the event thread. Under Xvfb with no
window manager, about 1 robot click in 20 on that window went missing. Lists, pickers and
tables still use the real mouse.

## Re-recording the live responses

The services change between releases. The quickest check is `./build.sh livecheck`: it runs
every plugin's real search code against the live services, for human, mouse and rat, and prints
PASS or FAIL per search. To update the recordings, fetch the URLs in [live-fixtures/README.md](live-fixtures/README.md) again and save the bodies
over the old files, byte for byte. Then run the `*LiveResponseTest` suites and
`./build.sh screenshots`. The row counts in the tests will need updating.

## Adding a search plugin

1. Copy `plugins/uniprot-search` (the simplest) to `plugins/<name>-search`. In its `pom.xml`, change `artifactId`, `plugin.id`, `plugin.class` and the description. Add the module to the root `pom.xml` and as a dependency of `rone-gadget` (and to its assembly's include list).
2. The `SearchExtension` returns a `JMenu`. Build its items with `searchItem(text, "plugin:<name>:<action>", MySearch::new)`, or `speciesMenu(...)` for one item per species. They take the selection, remove duplicates and start the search. The `@Extension(ordinal = n)` sets the menu's place.
3. In `Search.getSearchResults(Object[] genes)`, return one `Object[]` per row, matching the column names passed to the constructor. Throw an exception with a clear message on failure; RONE shows it to the user. Use `WebClient` for HTTP, and read the service address from a `rone.<name>.url` system property, defaulting to the public service.
4. Test it against `StubServer` (from the plugin API's test jar) and against a recorded real response (`StubServer.live("<file>")`). Add it to `tools/livecheck`.
5. `setSearchSize(n)` sets how many selected values go to one `getSearchResults` call; use a large number to send the whole selection at once (as g:Profiler does). `setThreadPoolSize(n)` sets how many calls run at once; keep it at 1 for services with rate limits.

The plugin API, PF4J and org.json are `provided` scope: RONE supplies them at run time.

## GarudaSDK notes

These come from reading the SDK 2.0 classes and testing against the stand-in core.

- The core address is fixed at `localhost:9000`.
- With no core running, the backend constructor throws `NetworkConnectionException`.
- A `terminateGadget` message from the core calls `System.exit`.
- If the SDK receives a notification type it doesn't know, its reader thread stops, and the connection goes quiet. `GarudaHandler` treats a lost connection as disconnected, and reconnects when the user next sends something.
- The SDK uses Jackson 1.9 (`org.codehaus.jackson`) and log4j 1.x (supplied by reload4j). `log4j.properties` in `rone-app` sets the SDK's logging to warnings and errors only.
- Garuda 1.4 finds gadgets by scanning `gadgets/<UUID>/gadget_config.xml` at start-up, and can install `.zip` and `.tar.gz` packages from its `to_install` folder through the Gadget Installer.

## Releasing

1. Set the version: `./mvnw versions:set -DnewVersion=X.Y.Z` (the gadget config picks it up).
2. Add an entry to `CHANGELOG.md`.
3. Run `./build.sh` and `./build.sh screenshots`.
4. Run `./build.sh release` and commit the result. It copies the built zip to `download/`, where the README's Download link points, and writes its SHA-256 in the README. A test fails if the two don't match. If the version changed, update the version in the README's Download line.
5. Tag `vX.Y.Z` and attach `rone-gadget/target/619b7ead-7275-41f3-b130-604bdb743946.zip` to the GitHub release. Keep that file name: Garuda's Gadget Installer needs the zip named by the UUID of the folder inside it.
