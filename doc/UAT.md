# RONE 2.0 user acceptance test

Run this on a Windows PC with the Garuda 1.4 Community Pack, starting from the built
`619b7ead-7275-41f3-b130-604bdb743946.zip`. Each step says what to do and what should happen. Mark each step
**Pass** or **Fail**, and add a note for any failure.

You need:
- `619b7ead-7275-41f3-b130-604bdb743946.zip`, from `./build.sh` or the CI build.
- The example files `examples/expression.csv` and `examples/pathways.csv`.
- An internet connection, for the plugin steps (section C).

## A. Install from the zip

| # | Do | Expect | Result |
|---|---|---|---|
| A1 | Close Garuda. Make sure `<Garuda>\gadgets\619b7ead-7275-41f3-b130-604bdb743946` does not exist; if it does, move it out of `gadgets\` | Garuda's gadget list has no RONE | |
| A2 | Start Garuda. Open the **Gadget Installer** and install `619b7ead-7275-41f3-b130-604bdb743946.zip` | The installer reports success. The folder `gadgets\619b7ead-…` now holds `RONE-2.0.0.jar`, `plugins\` (9 jars), `config.txt`, `gadget_config.xml`, `icons\` and `snapshots\`, with no extra subfolder inside it | |
| A3 | On the Dashboard, search for "RONE" and click it | It shows the RONE icon. The details read: Category *Database, Pathways*, Provider *Carlin Connell, Queensland University, Sony CSL*, and the 2.0 description. The preview shows the new screenshots | |
| A4 | Double-click RONE | The RONE window opens, titled "RONE", with the *File*, *Table*, *Plugins* and *Help* menus. A welcome prompt shows the version (2.0.0), the author (Carlin R. Connell) and the manual link. No error appears | |
| A4a | In the welcome prompt, click **Open Manual** | The README opens in the web browser | |
| A4b | Close RONE, start it again from the Dashboard, tick **Don't show this again**, click **Close**. Restart RONE | The welcome does not appear. *Help › Welcome Screen* still shows it | |
| A4c | *Help › About RONE*, then *Help › User Manual* | About shows the version, author, licence and project page. User Manual asks before opening the browser | |
| A5 | Open *Plugins* | It lists *Reactome*, *TargetMine*, *InterMine*, *Ensembl*, *UniProt*, *g:Profiler*, *STRING*, *NCBI* and *Percellome*, in that order | |

## B. Tables

| # | Do | Expect | Result |
|---|---|---|---|
| B1 | *File › Import › from File*, open `expression.csv`, choose CSV, OK | A tab named `expression.csv` opens with 5 rows (TP53, EGFR, BRCA1, MYC, KRAS) and the columns Gene, Log2FC and PValue | |
| B2 | Right-click the **Log2FC** header › *Sort by Log2FC*, then right-click again › *Log2FC (↑)* | The rows sort ascending (−1.8 first), then descending (3.1 first). Numbers sort as numbers | |
| B3 | Right-click a header › *Clear* | The original order comes back | |
| B4 | Click the **Gene** header, then *File › Export › to Table*, enter `Genes only`, OK | A new tab `Genes only` opens with one column of 5 genes | |
| B5 | Select the whole table (click a cell, Ctrl+A), *File › Export › to File*, save as `test.csv` on the Desktop | The file opens in Notepad with the header row and 5 rows. Saving over it again asks before replacing | |
| B6 | Close the `Genes only` tab with its **×** | The tab closes | |

## C. Plugins (live services)

| # | Do | Expect | Result |
|---|---|---|---|
| C1 | Click the **EGFR** cell, then *Plugins › Reactome › with Gene Symbols* | A `Reactome` tab fills within about 30 seconds with EGFR pathways (about 78 rows), with stable IDs `R-HSA-…` | |
| C2 | Click **TP53**, then *Plugins › TargetMine › with Human Gene Symbols* | A `TargetMine` tab opens with about 189 rows, every one *Homo sapiens* | |
| C3 | Click **TP53**, then *Plugins › TargetMine › with Gene Symbols (all organisms)* | About 290 rows, including *Rattus norvegicus* | |
| C3a | Click **TP53**, then *Plugins › InterMine › HumanMine (human) › Pathways*, then *GO Annotations* | `HumanMine Pathways` (about 91 rows) and `HumanMine GO Annotations` (about 209 rows), every row *Homo sapiens* | |
| C3b | In a new table with **Trp53**, run *InterMine › MouseMine (mouse) › Pathways*; with **Tp53**, *AllianceMine (rat) › Pathways* | MouseMine gives mouse rows only; AllianceMine (rat) gives *Rattus norvegicus* rows only | |
| C3c | Select **TP53** and **EGFR**, then *Plugins › Ensembl › Gene IDs and Locations › Human* | 2 rows: ENSG00000141510 on chromosome 17 (strand −) and ENSG00000146648 on chromosome 7 (strand +) | |
| C3d | Click **TP53**, then *Plugins › UniProt › Proteins for Gene Symbols › Human* | 1 row: P04637, P53_HUMAN, length 393, with function and disease text and no `{ECO:…}` tags | |
| C3e | Click the **Gene** header, then *Plugins › g:Profiler › Functional Enrichment of Selection › Human* | About 200 terms; the top one is KEGG *Breast cancer*. The *Genes* column lists which of the 5 genes are in each term | |
| C3f | With the Gene column still selected, *g:Profiler › Convert to Ensembl IDs › Human* | 5 rows, one Ensembl ID per gene | |
| C3g | Select **TP53** and **EGFR**, then *Plugins › STRING › Interaction Partners › Human* | 20 rows, 10 partners per gene, with scores between 0 and 1 | |
| C3h | Click the **Gene** header, then *STRING › Functional Enrichment of Selection › Human* | Several hundred terms (GO, KEGG, Reactome, …), each with an FDR | |
| C3i | Click **TP53**, then *Plugins › NCBI › Gene Summaries › Human*, then *GEO Data Sets › Human* | Gene: 1 row, ID 7157, 17p13.1, with a summary. GEO: up to 20 rows of `GSE…` series | |
| C3j | Type a made-up symbol (for example in a new table, or use **NOTAGENE123**) and run Ensembl, UniProt, STRING partners and NCBI Gene on it | Each finishes with 0 rows and no error | |
| C4 | Select a gene, then use any *Percellome* search | An error says Percellome is offline (expected: the service has been down since 2025). RONE keeps working | |
| C5 | Turn off the network, then repeat C1 | The tab shows that the search failed, and an error window explains why. Turn the network back on | |

## D. Join

| # | Do | Expect | Result |
|---|---|---|---|
| D1 | Import `pathways.csv` | A tab with 6 rows opens | |
| D2 | *Table › Join Table*. Table A = expression.csv (include Gene, Log2FC, PValue); Table B = pathways.csv (include Pathway); constraint Gene = Gene; type LEFT INCLUSIVE; name `Joined`; **Join Tables** | A `Joined` tab with 6 rows: TP53 has a blank pathway, EGFR appears twice | |
| D3 | Repeat with INNER, then LEFT EXCLUSIVE, then FULL OUTER EXCLUSIVE (new names each time) | 5 rows; 1 row (TP53); 2 rows (TP53, PTEN) | |
| D4 | Join the Reactome tab (C1) with the TargetMine tab (C2) on **Gene Symbol** with INNER | It completes, giving one row for each pair of matching pathway rows | |

## E. Garuda: sending and receiving

| # | Do | Expect | Result |
|---|---|---|---|
| E1 | In `expression.csv`, click the **Gene** header, then *File › Export › to Garuda › as Genelist (txt)* | Garuda's panel slides in, listing gadgets that accept gene lists (for example Reactome Pathways Browser, Gene ID Converter, PANTHER) | |
| E2 | Click outside the panel | The panel closes without sending | |
| E3 | Repeat E1 and double-click **Reactome Pathways Browser** | That gadget opens with the 5 genes | |
| E4 | Repeat E1 and double-click **Gene ID Converter**. Convert the genes, then send the result back to RONE | RONE asks *"Gene ID Converter sent RONE a file. Import it as a new table?"* **Continue** opens a new tab with the converted IDs | |
| E5 | Repeat E4, but click **Cancel** in RONE | No tab opens. The sending gadget is told the import was declined, and neither program hangs | |
| E6 | Send a result from the **Reactome gadget** (UUID `1bd616c8-…`, which has a setting in `config.txt`) to RONE | It imports **without asking**, with the columns named in `config.txt` | |
| E7 | Close RONE, then send something to RONE from another gadget | Garuda starts RONE, or offers to, and the data arrives | |

## F. Robustness and removal

| # | Do | Expect | Result |
|---|---|---|---|
| F1 | Start RONE while Garuda is **not** running (`java -jar RONE-2.0.0.jar` in the gadget folder) | RONE opens and works for files, plugins and joins. *to Garuda* says it can't connect | |
| F2 | With RONE open, close Garuda | RONE either stays usable or closes cleanly, with no error loop | |
| F3 | In the gadget folder, run `java -cp RONE-2.0.0.jar rone.app.SelfTest` | It ends with `All checks passed.` | |
| F4 | Uninstall RONE in Garuda (or delete its gadget folder with Garuda closed), then reinstall from the zip | The reinstall works as in A2 to A4 | |

## Sign-off

| Tester | Date | Garuda version | Windows version | Java version | Overall |
|---|---|---|---|---|---|
| | | | | | |

## Run of 2026-12-18 (Claude, driving the screen of a Windows 11 PC)

Garuda Community 1.4 Pack, Java 1.8.0_513, 5120×1440 display, NVIDIA RTX 3080. Final build: master `205c1bd`.
Garuda was started with `_JAVA_OPTIONS=-Dsun.java2d.d3d=false`, because its Dashboard does not repaint otherwise on this PC.
RONE now turns Direct3D off for itself, so it no longer needs that setting.

| Steps | Result |
|---|---|
| A2–A5, A4b | Pass, including after uninstall and reinstall (F4). The Dashboard shows the new description, and *Don't show this again* is remembered |
| B1–B3, B5 | Pass |
| C1, C2, C3a (Pathways), C3c (TP53), C3d, C3e, C3g, C3i (Gene), C4 | Pass. C4 shows the offline message in the generic "Exception Thrown" window and leaves an empty Percellome tab |
| Other C steps | Not run on screen. `./build.sh livecheck` covers them (40/40 on this PC), except C3j and C5 |
| D1, D2 | Pass (6 rows, TP53 with a blank pathway, EGFR twice). F3 checks every join type |
| E1 | Pass. Garuda's panel needs a **double-click** |
| E4 send half | Pass. Gene ID Converter received the 5 genes, but its own Launch hangs because Windows 11 no longer includes `wmic` (see the README's troubleshooting section). Run by hand, its converter reads RONE's list correctly |
| E6 | Pass. Reactome gadget → RONE imported without asking, using the columns from `config.txt` |
| E4 return half (via Nandi File Gateway) | Pass. RONE asked first; **Continue** opened a tab with all 5 genes |
| E3, E5, E7, F2 | Not run |
| F1 | Pass: plugins work, and *to Garuda* says it can't connect. Before the Direct3D fix its windows were blank on this PC |
| F3 | Pass |
| F4 | Pass |
