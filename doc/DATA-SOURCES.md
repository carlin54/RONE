# Other data sources RONE could search

This survey covers databases that could become RONE plugins, beyond the three RONE 2.0 started
with (Reactome, TargetMine, Percellome). Ranks 1 to 6 are now built in; see
[What was built](#what-was-built). Each one was checked on 2026-12-13 with a real request
from a Windows PC running Garuda 1.4. Every source below answered **HTTP 200** to that
request. The licence and usage notes come from each provider's own documentation, linked
in the table.

RONE's plugin model works like this: the user selects some cells (usually gene symbols),
the plugin sends one web request per gene (or per batch), and the answers become the rows of
a new table. So the best candidates are free web services that take a gene identifier and
return tabular JSON or text.

## Ranked recommendations

| Rank | Source | What RONE would get | Fit | Effort | Licence / limits |
|---|---|---|---|---|---|
| 1 | **HumanMine / MouseMine** (InterMine) | Gene → pathways, GO terms, diseases, homologues | Same InterMine API as TargetMine, so the plugin code is already written and needs only a new service URL and view | Small | Open; no key |
| 2 | **Ensembl REST** (`rest.ensembl.org`) | Symbol → Ensembl/Entrez/UniProt IDs, location, biotype, orthologues | Very good. It also fixes RONE's most common problem, mixed identifier types | Small | Open; about 15 requests/s |
| 3 | **g:Profiler** (`biit.cs.ut.ee/gprofiler/api`) | One whole gene list → enriched GO, KEGG, Reactome, WikiPathways and TF terms | Good, but the input is the whole selection rather than one gene at a time, which needs a small plugin-API addition | Medium | Free; no key ([docs](https://biit.cs.ut.ee/gprofiler/page/apis)) |
| 4 | **STRING** (`string-db.org/api`) | Gene → interaction partners with scores; list → enrichment | Good | Small | CC BY 4.0; asks callers to pause about 1 s between calls ([docs](https://string-db.org/help/api/)) |
| 5 | **UniProt REST** (`rest.uniprot.org`) | Gene → protein accession, function, location, disease notes | Good | Small | CC BY 4.0; no key |
| 6 | **NCBI E-utilities** | Gene → Entrez summary, aliases, PubMed links | Fair: the responses are verbose | Medium | Free; 3 requests/s without an API key, 10 with one |
| 7 | **WikiPathways** | Pathways per gene | Fair. The old web service was retired (announced for 2024); the data is now served as static JSON files and SPARQL ([NAR 2024](https://pmc.ncbi.nlm.nih.gov/articles/PMC10767877)) | Medium | Open data |
| 8 | **Enrichr**, **PANTHER** | Enrichment of a gene list | Already Garuda gadgets in the 1.4 pack, so RONE can just send them the list (see the README's ecosystem examples). A plugin would duplicate them | — | Free |
| 9 | **KEGG REST** (`rest.kegg.jp`) | Gene → KEGG pathways | **Not recommended as a built-in plugin.** KEGG's API is "made available only for academic use by academic users", with a limit of 3 calls per second ([KEGG API](https://www.kegg.jp/kegg/rest/)). Shipping it to every Garuda user would put non-academic users in breach. The KEGG Translator gadget already covers KEGG inside Garuda | — | Academic only |

## My recommendation

The first plugin to build is **HumanMine/MouseMine**. It is the cheapest (a copy of the
TargetMine plugin with a different service root and view), and it adds mouse data, which
matters for toxicogenomics users now that Percellome is offline.

The next two are **Ensembl** (identifier mapping) and **g:Profiler** (list enrichment). All
three are stable, open, keyless and well documented. I would skip KEGG because of its licence,
and skip Enrichr and PANTHER because they are already gadgets.

## What was built

Carlin asked for all six recommended sources (ranks 1 to 6). They are built as plugins, each
tested against a local stub and against responses recorded live on 2026-12-13
([`live-fixtures/`](live-fixtures/)):

| Plugin | Service and version on 2026-12-13 | Notes from the live check |
|---|---|---|
| InterMine | HumanMine (API 34), MouseMine (API 25), FlyMine (API 35), WormMine (API 33) and YeastMine (API 35) at the Alliance, AllianceMine (API 35) | The InterMine registry no longer lists HumanMine, WormMine or YeastMine, but they answer. RatMine and ZebrafishMine are gone; AllianceMine holds rat and zebrafish genes, so those menu items add a `Gene.organism.name` constraint. FlyMine and HumanMine sometimes reset connections; `WebClient` retries |
| Ensembl | REST API 15.12, GRCh38 | `POST /lookup/symbol` leaves unknown symbols out; a single GET answers 400 |
| UniProt | rest.uniprot.org | Unknown genes give a header-only TSV |
| g:Profiler | biit.cs.ut.ee/gprofiler | 207 terms for TP53, EGFR, BRCA1, MYC, KRAS; unknown genes convert to "None" |
| STRING | 12.5 | Unknown genes answer 404 with "not found", which RONE treats as no rows |
| NCBI E-utilities | eutils | No API key, so RONE waits 400 ms between requests; requests carry `tool=RONE` and no e-mail |

Not built: WikiPathways (no gene-level web service any more), Enrichr and PANTHER (already
Garuda gadgets), KEGG (academic-only licence). FAANGMine (farm animals) and
HymenopteraMine are live InterMines that could be added to the InterMine plugin's list in one
line each, if anyone needs them.

## Status of the shipped plugins

| Plugin | Service | Status on 2026-12-13 |
|---|---|---|
| Reactome | `reactome.org/AnalysisService` (release 98) | **Live.** Real responses for EGFR and TP53 are recorded in [`live-fixtures/`](live-fixtures/), and the parser is tested against them |
| TargetMine | `targetmine.mizuguchilab.org` (API v35, release 26r3) | **Live.** Recorded the same way. A LOOKUP matches every organism (TP53 gives 290 rows, human and rat mixed; EGFR 332 across human, mouse and rat), so the plugin now has a *Human Gene Symbols* item that adds `extraValue="H. sapiens"`. That form was checked live: "Homo sapiens" silently returns 0 rows |
| Percellome | `percellome.nihs.go.jp` | **Offline.** The domain no longer resolves (NXDOMAIN). NIHS says the system is [unavailable during a system update](https://www.nihs.go.jp/tox/percellome.html). The plugin is kept, tested against its documented API ([PercellomeWebAPI.pdf](https://www.nihs.go.jp/tox/file/PercellomeWebAPI.pdf)), and says plainly that the service is offline. If it returns at a new address, start RONE with `-Drone.percellome.url=...` |

Every plugin's address can be overridden in the same way, with `rone.reactome.url`,
`rone.targetmine.url` or `rone.percellome.url`, for mirrors or local copies.
