# Changelog

## 2.0.0 (2026-12-13)

A rebuild of RONE for handing over to the Garuda maintainers. The look and the workflows are
the same as 1.2.2. The version 1 code is tagged `v1-legacy`.

### Added
- **Six new data sources, as plugins:** InterMine (HumanMine, MouseMine, FlyMine, WormMine, YeastMine, and AllianceMine for rat and zebrafish: pathways and GO annotations), Ensembl (gene IDs and locations), UniProt (reviewed proteins), g:Profiler (enrichment of the selection, ID conversion), STRING (interaction partners, enrichment) and NCBI (Gene summaries, GEO series). Species are chosen per search: human, mouse or rat.
- **`./build.sh livecheck`** runs every plugin search against the live services.
- **Welcome screen and Help menu.** A welcome prompt at start-up (with *Don't show this again*) names the author and links to the manual on GitHub. *Help* has *User Manual*, *Welcome Screen* and *About RONE*. A browser opens only after you press a button.
- **TargetMine *with Human Gene Symbols*.** A plain TargetMine lookup matches the symbol in every organism (TP53 also returns rat *Tp53*). The new item limits results to human genes.
- **Self-test.** `java -cp RONE-2.0.0.jar rone.app.SelfTest` checks Java, the GarudaSDK, `config.txt`, the plugins and the database without opening a window.
- **One-command build.** `build.sh` / `build.cmd`, with a Maven wrapper, produce the installable gadget zip.
- **Plugin service addresses can be overridden** with `-Drone.<plugin>.url` (for example `-Drone.reactome.url`).
- **The "data received" question names the sender** and says how to skip it next time.
- 460 automated tests, including UI tests that drive the real windows and Garuda tests against a stand-in core.
- A full manual in the README with generated screenshots, ecosystem examples, and a survey of other data sources.

### Changed
- **New logo everywhere.** RONE's windows, taskbar icon, welcome and About screens use the blue logo the README already had, in sizes from 16 to 256 pixels. The Garuda tile image is now 64 x 64 (as in version 1) and filled to its edges; the first 2.0 builds shipped 32 x 32, which Garuda draws at actual size in the corner of the tile. The artwork is `tools/logo/rone-logo.svg`.
- **New gadget UUID: `619b7ead-7275-41f3-b130-604bdb743946`**, the one the Garuda team issued for RONE (June 2020). Version 1 used `11136dd6-baa0-49c0-9c1e-d2bec673eec6`, which is the UUID of the GarudaSDK's AlgoBuilder sample gadget. Remove an old `gadgets\11136dd6-…` folder when upgrading, or Garuda lists RONE twice.
- **Provider name** is now "Carlin Connell, Queensland University, Sony CSL", matching the Garuda Community Gateway listing (republished that way in July 2021).
- **The installable zip is in the repository**, in [`download/`](download/), so you don't have to build RONE to install it. The README lists its SHA-256 checksum.
- Built with Maven in modules (plugin API, nine plugins, app, gadget) instead of Eclipse projects with jars checked in.
- The database is now HSQLDB, replacing Apache Derby. Derby was retired in 2025, and it can't do FULL OUTER joins, which RONE offers.
- Compiled for Java 8, so RONE runs on the Java that Garuda 1.4 installs.
- The Reactome plugin calls the current Reactome Analysis Service directly, with paging.
- The TargetMine plugin calls the InterMine REST API directly. The InterMine client library is no longer needed.
- The Percellome plugin uses the species you choose for probe searches too, and reports clearly that the Percellome service is offline (since 2025).
- Network calls have timeouts and retry on temporary errors. HTTPS certificates are checked against Java's and the operating system's authorities, so an old Java 8 (as Garuda installs) can still reach services with newer certificates, such as g:Profiler's.
- Updated libraries: PF4J 3.16, org.json, commons-io, SLF4J 2. log4j 1.x is replaced by reload4j.
- The licence is stated correctly as GPL v3 (the README said LGPL; the LICENCE file and source headers are GPL v3).

### Fixed
- **Blank windows on some Windows PCs.** RONE now turns off Java's Direct3D drawing at start-up (unless you set `-Dsun.java2d.d3d` yourself). With it on, Java 8 left every RONE window blank on a Windows 11 PC with an NVIDIA RTX 3080.
- **File choosers** for import and export open in your Documents folder, then the last folder used, instead of the install folder.
- The gadget zip is named by RONE's UUID and holds one folder of the same name, which is what Garuda's Gadget Installer needs. (It said "No gadget folder present" before.)
- **Join dialog:** choosing a table wiped the columns you had picked; the pickers could come up empty; only INNER joins worked, because the join-type labels didn't match; a table couldn't be joined with itself; the dialog was too narrow for its controls.
- Cancelling the file chooser or the format question threw an error.
- Importing an empty file now says the file is empty.
- Exporting asked nothing before overwriting a file. It now asks.
- Data sent as a stream by another gadget was silently ignored, leaving the sender waiting with no answer. RONE now replies that it accepts files only.
- Sorting compared numbers as text (10 before 9).

### Removed
- The struck-out "How to create/install plugins?" README sections.
- The version 1 screenshots and PDF manual. They are still available under the `v1-legacy` tag.
