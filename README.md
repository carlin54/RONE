<h1>RONE <img src="rone-gadget/src/gadget/icons/roneicon-128.png" align="right" width="64" alt="RONE icon"></h1>

RONE is a gadget for the [Garuda platform](http://www.garuda-alliance.org/) that brings data
from several sources together in one place. You can:

- load tables from files, or have other Garuda gadgets send them in;
- sort, select and copy parts of tables;
- search **Reactome** and **TargetMine** for the genes you select;
- join any two tables on matching columns (seven kinds of SQL join);
- send a selection on to other gadgets, such as Enrichr, PANTHER or the Reactome Pathways Browser.

It is written in Java (Swing) and uses GarudaSDK 2.0, an embedded HSQLDB database and PF4J
plugins. It runs on Java 8 or newer, which includes the Java 8 runtime that the Garuda 1.4
Community Pack installs.

## Videos

Click a picture to watch the video on YouTube.

| Tutorial | Install and test |
|:---:|:---:|
| [![Watch the RONE tutorial on YouTube](doc/images/video/tutorial.png)](https://youtu.be/vNsAvKBrpTY) | [![Watch RONE being installed and tested on YouTube](doc/images/video/install-and-test.png)](https://youtu.be/d8UEUMZ8mOI) |
| **[From gene clusters to answers](https://youtu.be/vNsAvKBrpTY)** (5 minutes, narrated). Uses RONE on two gene clusters from a published mouse liver study: enrichment, interaction partners, joins and export. | **[Installing and testing RONE in Garuda 1.4](https://youtu.be/d8UEUMZ8mOI)** (5 minutes, captions only). Installs the zip with the Gadget Installer, then tries the imports, searches, joins and exports. |

![RONE showing Reactome results for EGFR](doc/images/manual/07-reactome-results.png)

## Download

**[⬇ Download RONE 2.0.0 for Garuda](https://github.com/carlin54/RONE/raw/master/download/619b7ead-7275-41f3-b130-604bdb743946.zip)** (`619b7ead-7275-41f3-b130-604bdb743946.zip`, 4.5 MB). No build needed.

SHA-256: `8b0de8de5d37dd38191f634d1414c21a888822db697c74d7238c4e99c26e6560`

To check your download, run this in the folder you saved it to. The result should match the line above.

- Windows: `certutil -hashfile 619b7ead-7275-41f3-b130-604bdb743946.zip SHA256`
- Mac or Linux: `shasum -a 256 619b7ead-7275-41f3-b130-604bdb743946.zip`

The zip is the ready-to-install gadget, kept in this repository at [`download/`](download/). Install it
with Garuda's Gadget Installer as described under [Install](#install). It also runs without Garuda
(`java -jar RONE-2.0.0.jar` in the unzipped folder). Java 8 or newer is the only requirement.

## Contents

Click a heading below to expand it.

- [Download](#download)
- [Install](#install)
- [Quick start](#quick-start)
- [Manual](#manual)
- [RONE in the Garuda ecosystem](#rone-in-the-garuda-ecosystem)
- [Other data sources](#other-data-sources)
- [Troubleshooting](#troubleshooting)
- [Building from source](#building-from-source)
- [What is and isn't verified](#what-is-and-isnt-verified)
- [Licence](#licence)

## Install

<details>
<summary>How to install RONE</summary>

You need the Garuda platform (the Community Pack 1.4 is the current release) and Java 8 or
newer. Garuda's installer sets up Java 8; check with `java -version`.

1. [Download `619b7ead-7275-41f3-b130-604bdb743946.zip`](https://github.com/carlin54/RONE/raw/master/download/619b7ead-7275-41f3-b130-604bdb743946.zip). You don't need to build anything.
2. Install it in either of these ways:
   - **Gadget Installer:** open Garuda's Gadget Installer (Dashboard › *Installer*), click
     *Select Files* and choose the zip. Don't rename the zip: the installer looks for a folder
     inside it with the same name as the file.
   - **By hand:** close Garuda, then unzip into `<Garuda folder>\gadgets\`. The zip holds one
     folder, `619b7ead-7275-41f3-b130-604bdb743946` (RONE's UUID); Garuda finds gadgets by
     scanning `gadgets\` when it starts.
3. Start Garuda. RONE appears on the Dashboard under *Database* and *Pathways*.

**Upgrading from RONE 1.x:** version 1 used a different gadget folder,
`gadgets\11136dd6-baa0-49c0-9c1e-d2bec673eec6` (the UUID of the SDK's sample gadget). Close
Garuda and delete that folder, or Garuda shows two RONEs on the Dashboard.

**Without Garuda:** unzip anywhere and run `java -jar RONE-2.0.0.jar` in the
`619b7ead-7275-41f3-b130-604bdb743946` folder (or double-click the jar). Everything except sending to and
receiving from other gadgets works.

The gadget folder contains:

| File | Purpose |
|---|---|
| `RONE-2.0.0.jar` | The application (it can also be run on its own: `java -jar RONE-2.0.0.jar`) |
| `plugins/` | The nine search plugins |
| `config.txt` | [Import settings](#manual) for data that other gadgets send |
| `gadget_config.xml`, `icons/`, `snapshots/` | What Garuda needs to list and launch RONE |

To check an installation without opening any windows, run this in the gadget folder:

```
java -cp RONE-2.0.0.jar rone.app.SelfTest
```

It checks the Java version, the GarudaSDK, `config.txt`, that every plugin starts, and every
join type, then prints `All checks passed.`

</details>

## Quick start

1. *File › Import › from File*, and open [`examples/expression.csv`](examples/expression.csv).
2. Click **EGFR**, then choose *Plugins › Reactome › with Gene Symbols*. A *Reactome* tab opens with every pathway that contains EGFR.
3. Import [`examples/pathways.csv`](examples/pathways.csv) and use *Table › Join Table* to join it to the expression table on **Gene**.
4. Click the **Gene** column header of the result, then choose *File › Export › to Garuda › as Genelist (txt)* and pick a gadget, such as Enrichr.

## Manual

The screenshots below are generated by an automated test (`./build.sh screenshots`) that
drives the real application. Search results in the pictures are real answers from Reactome
and TargetMine, recorded on 2026-12-13 ([doc/live-fixtures](doc/live-fixtures/README.md)).
Windows draws a title bar around each window; the pictures leave it out.

<details>
<summary>Welcome screen and Help menu</summary>

When RONE starts it shows a short welcome, with the author and a link to this manual. Tick
**Don't show this again** to skip it in future. That choice is saved in
`~/.rone/settings.properties` (on Windows, `C:\Users\<you>\.rone\`).

![The welcome screen](doc/images/manual/01a-welcome.png)

The **Help** menu has:
- **User Manual**: asks, then opens this page in your web browser. **Copy Link** copies the address instead.
- **Welcome Screen**: shows the welcome again.
- **About RONE**: the version, author, licence and project page.

![Help menu](doc/images/manual/01b-help-menu.png)
![About RONE](doc/images/manual/01c-about.png)

</details>

<details>
<summary>How to import a file</summary>

RONE reads comma-separated (`.csv`) and tab-delimited text. The first row gives the column names.

1. Choose *File › Import › from File*.

   ![File › Import menu](doc/images/manual/02-file-import-menu.png)
2. Pick the file and click **Open**.

   ![Choosing a file](doc/images/manual/03-choose-file.png)
3. Choose the format. RONE guesses it from the file extension. Click **OK**.

   ![Choosing CSV or tab-delimited](doc/images/manual/04-file-type.png)
4. The table opens in a new tab, named after the file. Close a tab with its **×**.

   ![The imported table](doc/images/manual/05-imported-table.png)

Quoted fields, commas inside quotes, and files with a byte-order mark are handled. An empty
file is reported as an error instead of opening an empty tab.

</details>

<details>
<summary>How to sort a table</summary>

Right-click a column header to sort by that column.

![Header menu: Sort by Log2FC](doc/images/manual/05a-sort-menu.png)

- **Sort by *column*** sorts ascending. Choosing the same column again switches between ascending (↓) and descending (↑).
- **Order by *column*** adds that column as a tie-breaker after the columns already sorted, so you can sort by *A*, then *B*, then *C*.
- **Clear** returns the rows to their original order.

Numbers sort as numbers (so 10 comes after 9), and text sorts alphabetically.

![Sorted by Log2FC, descending](doc/images/manual/05b-sorted-descending.png)

</details>

<details>
<summary>How to select cells and copy them to a new table</summary>

- Click a cell, or drag across several cells. Ctrl-click adds more cells.
- Click a **column header** to select the whole column; Ctrl-click more headers to add columns.
- Export, plugins and *to Garuda* all work on the selection. With nothing selected, export uses the whole table.

To copy the selection into a new tab, choose *File › Export › to Table* and give the table a name.

![File › Export menu](doc/images/manual/05c-export-menu.png)
![Naming the new table](doc/images/manual/05d-export-to-table-name.png)
![The new table](doc/images/manual/05e-new-table.png)

</details>

<details>
<summary>How to export to a file</summary>

Choose *File › Export › to File*, choose a folder and a name, and click **Save**. RONE writes a
CSV file with the column names first and the rows in the order you see them, sorted as shown.
If the file exists, RONE asks before replacing it.

</details>

<details>
<summary>How to search online databases (plugins)</summary>

Plugins search online databases for the values you select, usually gene symbols, and put the
answers in a new tab. Select the genes first; then choose a search from the *Plugins* menu.

![Plugins › Reactome menu](doc/images/manual/06-plugins-reactome-menu.png)

The search runs in the background, so you can carry on working. Each gene is searched once
even if it is selected several times. If a search fails (no network, or the service is down),
the tab says so and an error window gives the reason.

**Reactome** (*Plugins › Reactome › with Gene Symbols*) runs a [Reactome](https://reactome.org)
pathway analysis for each gene. You get every pathway that contains the gene, in every species
Reactome covers, with its statistics.

| Column | Meaning |
|---|---|
| Gene Symbol | The gene you searched |
| Species Name | The pathway's species |
| Pathway Name, Pathway stId | The pathway and its stable Reactome ID (`R-HSA-…`) |
| Pathway Disease Association | `true` for disease pathways |
| Lowest Level Pathway | `true` if the pathway has no sub-pathways |
| Entities Ratio, Entities pValue, Entities FDR | Reactome's over-representation statistics |

**TargetMine** searches [TargetMine](https://targetmine.mizuguchilab.org), an InterMine
database for drug-target discovery. It has two searches:

- *with Human Gene Symbols* finds human genes only. Use this one for human data.
- *with Gene Symbols (all organisms)* matches the symbol in every organism TargetMine holds. For TP53 it returns rat *Tp53* as well as human *TP53*, and for EGFR also mouse and rat.

![Plugins › TargetMine menu](doc/images/manual/08a-plugins-targetmine-menu.png)
![TargetMine results for TP53](doc/images/manual/08-targetmine-results.png)

Columns: Gene Primary Identifier (the Entrez Gene ID), Gene Symbol, Name, Pathways Identifier,
Pathways Name, Organism Name, Gene Pathways Label 1 and 2 (the KEGG pathway class).

RONE ships with nine plugins. Each has its own submenu under *Plugins*:

![The Plugins menu](doc/images/manual/08b-plugins-menu.png)

| Plugin | What you get | Species | Selection is searched |
|---|---|---|---|
| Reactome | Pathways per gene, with statistics | all Reactome species | one gene at a time |
| TargetMine | Pathways per gene (drug-target warehouse) | human, or all | one gene at a time |
| InterMine | Pathways or GO annotations per gene, from HumanMine, MouseMine, FlyMine, WormMine, YeastMine and AllianceMine (rat, zebrafish) | one menu per mine | one gene at a time |
| Ensembl | Ensembl gene ID, name, biotype, chromosome, start, end, strand, assembly | human, mouse, rat | up to 1000 genes per request |
| UniProt | Reviewed (Swiss-Prot) protein accession, name, length, function, location, disease; unreviewed (TrEMBL) entries when a gene has no reviewed one, marked in *Review Status* | human, mouse, rat | one gene at a time |
| g:Profiler | *Functional Enrichment of Selection*: GO, KEGG, Reactome, WikiPathways, TF, HPO terms enriched in the selected list (adjusted p < 0.05). *Convert to Ensembl IDs* | human, mouse, rat | the whole selection as one list |
| STRING | *Interaction Partners*: the 10 strongest partners of each gene, with evidence scores. *Functional Enrichment of Selection* | human, mouse, rat | partners: 50 genes per request; enrichment: the whole selection |
| NCBI | *Gene Summaries*: NCBI Gene ID, official name, location, aliases, RefSeq summary. *GEO Data Sets*: up to 20 GEO series mentioning each gene | human, mouse, rat | one gene at a time, at most 3 requests a second |
| Percellome | Toxicogenomics data from NIHS Japan | mouse, rat | **offline since 2025** |

For a species-specific search, pick the species in the submenu. Use the symbol as that
species writes it: *TP53* for human, *Trp53* for mouse, *Tp53* for rat. A symbol a database
does not know gives no rows rather than an error.

**InterMine.** Each mine has *Pathways* and *GO Annotations*. RatMine and ZebrafishMine have
closed, so rat and zebrafish genes come from the Alliance of Genome Resources' AllianceMine.

![Plugins › InterMine menu](doc/images/manual/08c-intermine-menu.png)
![HumanMine pathways for TP53](doc/images/manual/08d-humanmine-results.png)

**Enrichment** (g:Profiler and STRING) treats your selection as one gene list, so select the
whole list first, for example by clicking the column header. The *Genes* column says which
of your genes are in each term.

![Plugins › g:Profiler menu](doc/images/manual/08e-gprofiler-menu.png)
![g:Profiler enrichment of five genes](doc/images/manual/08f-gprofiler-results.png)

**STRING** and **Ensembl** results for TP53 and EGFR:

![STRING interaction partners](doc/images/manual/08g-string-partners.png)
![Ensembl gene IDs and locations](doc/images/manual/08h-ensembl-results.png)

**Percellome** (toxicogenomics data from NIHS Japan) is still installed, but the Percellome
service has been **offline since 2025**. NIHS says it is down for a system update. Searches
fail with a message saying so.

**Licences.** UniProt, STRING and Reactome data are CC BY 4.0, Ensembl, InterMine, g:Profiler
and NCBI data are free to use. Cite the database when you publish results.

</details>

<details>
<summary>How to join two tables</summary>

A join puts two tables side by side wherever chosen columns hold the same value, much like
`VLOOKUP` in a spreadsheet or `JOIN` in SQL. Open *Table › Join Table* and work down the
numbered sections:

![The join dialog](doc/images/manual/09-join-dialog.png)

1. **Table Select:** pick *Table A* and *Table B*. They can be the same table.
2. **Table A:** move the columns you want in the result from the left list to the right one, with **>>** or **Add All**.
3. **Table B:** the same for the second table.
4. **Join Operation:** pick a column from each table that should match, such as Gene and Gene, and click **Add Constraint (=)**. Add more pairs if rows must match on several columns. Choose the **Join Type**.
5. **Name Table:** name the result and click **Join Tables**.

![The joined table](doc/images/manual/10-join-result.png)

The seven join types:

| Join type | Keeps | Example (expression ⟕ pathways on Gene) |
|---|---|---|
| LEFT INCLUSIVE | Every row of A, with B's values where they match (blank where they don't) | All 5 genes; TP53 has no pathway, EGFR has two |
| LEFT EXCLUSIVE | Rows of A with **no** match in B | TP53 |
| RIGHT INCLUSIVE | Every row of B, with A's values where they match | All 6 pathway rows; PTEN has no expression values |
| RIGHT EXCLUSIVE | Rows of B with no match in A | PTEN |
| FULL OUTER INCLUSIVE | Every row of both | All of the above |
| FULL OUTER EXCLUSIVE | Rows of either table that have no match | TP53 and PTEN |
| INNER | Only rows that match in both | The 5 matched pathway rows |

The join runs in RONE's database, so large tables are fine. Only "=" matches are supported.
The result is an ordinary table: you can sort it, export it, search it or join it again.

</details>

<details>
<summary>How to receive data from another gadget</summary>

When another gadget sends RONE data (in that gadget, choose RONE as the target), RONE opens it
as a new table named after the sender. If `config.txt` has no
[import setting](#manual) for the sender, RONE first asks:

![Confirming data from Gene ID Converter](doc/images/manual/13-receive-from-gadget.png)
![The received table](doc/images/manual/14-received-table.png)

Without a setting, a `.csv` or `.tsv` file uses its first row as column names. Any other file
(such as a `.txt` gene list) is read one value per line, in a column named after the file
format. RONE accepts `txt` and `csv` files in the `genelist`, `ensemble` and `txt`/`csv`
formats.

</details>

<details>
<summary>How to set import settings for other gadgets (config.txt)</summary>

Some gadgets send tables without a header row. An import setting tells RONE the column names,
the separator, and whether to drop the first line. With a setting, RONE imports that gadget's
data without asking. The settings live in `config.txt` in RONE's gadget folder. Each gadget
gets three lines, keyed by the gadget's UUID (preferred) or its name:

```properties
# Reactome gadget, by UUID
Garuda.1bd616c8-86aa-4ea0-9783-70f7b35f916b.separator=,
Garuda.1bd616c8-86aa-4ea0-9783-70f7b35f916b.column_headers=Pathway, Species, Coverage (%), PVal, FDR, Entry
Garuda.1bd616c8-86aa-4ea0-9783-70f7b35f916b.skip_header=false

# A gadget by name: escape spaces in the name with a backslash
Garuda.My\ Example\ Gadget.separator=\t
Garuda.My\ Example\ Gadget.column_headers=Gene, Score
Garuda.My\ Example\ Gadget.skip_header=true
```

- `separator`: one character, or `\t` for tab. The old spelling `seperator` still works.
- `column_headers`: comma-separated names. Spaces around commas are ignored.
- `skip_header`: `true` to drop the first line of the data (because it holds the gadget's own headers), `false` to keep it.

A gadget's UUID is the name of its folder under `<Garuda folder>\gadgets\`, and is also in its
`gadget_config.xml`. RONE reads `config.txt` each time data arrives, so changes need no restart.

</details>

<details>
<summary>How to send data to another gadget</summary>

1. Select what to send. For a gene list, click the **Gene** column header.
2. Choose *File › Export › to Garuda* and a format. Use *Genelist* for gene symbols and *Ensemble* for Ensembl IDs, as a `.txt` file (one per line) or `.csv`.

   ![File › Export › to Garuda](doc/images/manual/11-export-to-garuda-menu.png)
3. Garuda lists the gadgets that accept that format. Double-click one to send the data and open it (a single click only selects it). Click outside the panel to close it without sending.

   ![Garuda's list of compatible gadgets](doc/images/manual/12-send-to-gadget.png)

The gadgets listed depend on what you have installed. The list above is illustrative (in the
screenshot test, a stand-in core supplies it).

</details>

## RONE in the Garuda ecosystem

These workflows use gadgets from the Garuda 1.4 Community Pack. RONE's side of each one is
covered by the automated tests. The other gadgets are described from their published
input and output formats (in their `gadget_config.xml`), not from tests; see
[What is and isn't verified](#what-is-and-isnt-verified).

<details>
<summary>1. From a differential-expression list to enriched pathways</summary>

1. Import your results table (gene symbol, log2 fold change, p-value), as in [`examples/expression.csv`](examples/expression.csv).
2. Sort by PValue and select the significant genes in the **Gene** column.
3. *Export › to Garuda › as Genelist (txt)* → **Enrichr** or **PANTHER** for an enrichment analysis, or → **Reactome Pathways Browser** to see the genes painted on pathway diagrams.

</details>

<details>
<summary>2. Mixed identifiers → one table</summary>

1. Send a gene list from RONE to **Gene ID Converter** (accepts `genelist` txt). It maps HGNC symbols to Entrez, Ensembl, UniProt and other IDs.
2. Send the converted table back to RONE. Add an [import setting](#manual) for Gene ID Converter so it arrives with proper column names and without the question.
3. Join it to your data on the symbol column, so every row has every identifier.

</details>

<details>
<summary>3. Pathways from two databases side by side</summary>

1. Select your genes and run both *Reactome › with Gene Symbols* and *TargetMine › with Human Gene Symbols*.
2. Join the Reactome tab and the TargetMine tab on **Gene Symbol** with INNER to see where they agree. Use LEFT EXCLUSIVE to see the pathways only Reactome reports.
3. Export the result to a file, or send the pathway column to another gadget.

</details>

<details>
<summary>4. Collect results from other gadgets</summary>

The **Reactome gadget** sends `csv` tables. With the shipped `config.txt` setting for its UUID
(`1bd616c8-…`), they arrive as tables with named columns, ready to join with your own data or
with a TargetMine search.

</details>

## Other data sources

<details>
<summary>Which databases RONE searches, and which it doesn't</summary>

[doc/DATA-SOURCES.md](doc/DATA-SOURCES.md) surveys the databases RONE could search, each
checked live, with their licences. The six recommended ones (InterMine, Ensembl, UniProt,
g:Profiler, STRING, NCBI) are now built in. KEGG is left out on purpose: its API is for
academic users only. Enrichr and PANTHER are already Garuda gadgets, so RONE sends them lists
instead.

Every plugin's address can be changed without rebuilding, for a mirror or if a service moves.
Start RONE with one of these Java options: `-Drone.reactome.url=…`, `-Drone.targetmine.url=…`,
`-Drone.percellome.url=…`, `-Drone.ensembl.url=…`, `-Drone.uniprot.url=…`,
`-Drone.gprofiler.url=…`, `-Drone.string.url=…`, `-Drone.ncbi.url=…`, or
`-Drone.intermine.<mine>.url=…` (for example `rone.intermine.humanmine.url`).

</details>

## Troubleshooting

<details>
<summary>Common problems and fixes</summary>

| Problem | What to do |
|---|---|
| *"Unable to connect to the Garuda Platform"* when sending | Start Garuda first. RONE talks to the Garuda core on `localhost:9000`. RONE also works without Garuda; only *to Garuda* and receiving data need it |
| A search tab shows an error | Check your internet connection and that the service is up. Percellome is offline. Run `./build.sh livecheck` (from source) to test every service at once |
| *"Could not make a secure connection … certificate is not trusted"* | Your Java is too old to know the site's certificate authority, and the operating system doesn't know it either. Install a current Java 8 (or newer) and start Garuda again |
| A search gives no rows | The database doesn't know that symbol in that species. Check the case: *TP53* (human), *Trp53* (mouse), *Tp53* (rat) |
| The Plugins menu says *No plugins installed* | The `plugins` folder must be next to `RONE-2.0.0.jar`. Run the self-test to see which plugins load |
| `UnsupportedClassVersionError` | Java is older than 8. Install Java 8 or newer |
| Data from a gadget has wrong or missing column names | Add an [import setting](#manual) for that gadget |
| The Garuda Dashboard draws once, then ignores clicks or doesn't redraw (seen on a 5120×1440 screen with an NVIDIA card) | A Java drawing problem with Direct3D. RONE turns Direct3D off for itself, so its own windows are fine. For Garuda's windows, start Garuda with Java's Direct3D drawing off: set the environment variable `_JAVA_OPTIONS=-Dsun.java2d.d3d=false`, then start Garuda |
| Gene ID Converter stays at *"Launching Process now..."* | A problem in that gadget, not RONE: it checks on its converter with the `wmic` command, which Windows 11 24H2 and later no longer include. Where Windows still offers it, add it back under *Settings › System › Optional features › Add an optional feature › WMIC* (needs an administrator), then start the gadget again. The converter itself reads RONE's gene lists as they are |
| Anything else | Run `java -cp RONE-2.0.0.jar rone.app.SelfTest` in the gadget folder and include its output in a bug report |

</details>

## Building from source

<details>
<summary>How to build and test RONE</summary>

You need a JDK 17 or newer (the code is compiled for Java 8, but the test tools need 17).
Maven is downloaded automatically by the wrapper if you don't have it.

```
./build.sh              # Linux/macOS: clean build, all tests, self-test, gadget zip
build.cmd               # Windows: the same
./build.sh quick        # gadget zip only, no tests
./build.sh screenshots  # regenerate the manual's screenshots
./build.sh run          # start the built RONE
./build.sh livecheck    # run every plugin search against the live services
```

The gadget is written to `rone-gadget/target/619b7ead-7275-41f3-b130-604bdb743946.zip`, and unpacked in
`rone-gadget/target/gadget/`. On Linux without a display, the UI tests run under `xvfb-run`
if it is installed. Set `JAVA8_HOME` to run the self-test on a real Java 8.

The project layout, test suites and how to add a plugin are described in
[doc/DEVELOPING.md](doc/DEVELOPING.md). Changes are listed in [CHANGELOG.md](CHANGELOG.md).

</details>

## What is and isn't verified

<details>
<summary>What the tests cover, and what still needs checking by hand</summary>

- **Tested automatically (on every build):**
  - 460 unit and UI tests. The UI tests click through the real windows.
  - GarudaSDK 2.0 messaging, against a stand-in Garuda core that speaks the SDK's protocol.
  - Every plugin against a local stub server, and its parser against complete real responses recorded from the live service.
  - Each compiled class targets Java 8.
- **Checked against the live services (2026-12-13), from a Windows PC on Java 8u172:**
  - `./build.sh livecheck`: all 40 searches pass, running the plugins' own code. That is Reactome, TargetMine, 7 InterMine entries (pathways and GO), and Ensembl, UniProt, g:Profiler (enrichment and conversion), STRING (partners and enrichment) and NCBI (Gene and GEO) for human, mouse and rat.
  - Garuda 1.4's gadget folder layout.
  - The self-test on a real Java 8 runtime.
- **Checked on screen in Garuda 1.4 (2026-12-30), under the new UUID `619b7ead-…`** ([video](https://youtu.be/d8UEUMZ8mOI)):
  - Installing the zip through the Gadget Installer, finding RONE on the Dashboard and starting it from there.
  - Sending a gene list from RONE to another gadget (Gene ID Converter).
- **Acceptance test:** [doc/UAT.md](doc/UAT.md) is a step-by-step check, starting from installing the zip in Garuda.
- **Not yet verified:**
  - The full on-screen acceptance test (2026-12-18) ran on the build with the old UUID. It has not been repeated in full since the switch to `619b7ead-…`; the install video covers part of it.
  - A full round trip through a real Garuda 1.4 core, with real gadgets sending to and receiving from RONE.
  - The UI tests have run on Linux only, though the look is the same on Windows, since RONE uses Java's own cross-platform look.
- **Known limitations:**
  - Percellome is offline.
  - GarudaSDK 2.0 (the latest; the 1.4 pack ships the same jar) depends on Jackson 1.9, which is no longer maintained.
  - The SDK closes the gadget when Garuda sends "terminate".

</details>

## Licence

RONE is free software under the [GNU General Public License v3](LICENCE). Copyright © 2021 Carlin R. Connell.
