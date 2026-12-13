# Live API fixtures

Raw response bodies from the public Reactome and TargetMine services, saved byte for byte with no reformatting. They are used as realistic data for the manual's screenshots. Each was fetched with a plain GET, with no authentication.

| File | HTTP status | Bytes | Fetched (UTC) | URL |
|---|---|---|---|---|
| `reactome-EGFR.json` | 200 | 32130 | 2026-12-13T01:19:42Z | <https://reactome.org/AnalysisService/identifier/EGFR?interactors=false&pageSize=500&page=1&sortBy=ENTITIES_PVALUE&order=ASC&resource=TOTAL&pValue=1&includeDisease=true> |
| `reactome-TP53.json` | 200 | 74024 | 2026-12-13T01:19:49Z | <https://reactome.org/AnalysisService/identifier/TP53?interactors=false&pageSize=500&page=1&sortBy=ENTITIES_PVALUE&order=ASC&resource=TOTAL&pValue=1&includeDisease=true> |
| `targetmine-TP53.json` | 200 | 37770 | 2026-12-13T01:21:22Z | <https://targetmine.mizuguchilab.org/targetmine/service/query/results?format=json&query=%3Cquery%20model%3D%22genomic%22%20view%3D%22Gene.primaryIdentifier%20Gene.symbol%20Gene.name%20Gene.pathways.identifier%20Gene.pathways.name%20Gene.pathways.organism.name%20Gene.pathways.label1%20Gene.pathways.label2%22%3E%3Cconstraint%20path%3D%22Gene%22%20op%3D%22LOOKUP%22%20value%3D%22TP53%22%2F%3E%3C%2Fquery%3E> |
| `targetmine-EGFR.json` | 200 | 49419 | 2026-12-13T01:21:25Z | <https://targetmine.mizuguchilab.org/targetmine/service/query/results?format=json&query=%3Cquery%20model%3D%22genomic%22%20view%3D%22Gene.primaryIdentifier%20Gene.symbol%20Gene.name%20Gene.pathways.identifier%20Gene.pathways.name%20Gene.pathways.organism.name%20Gene.pathways.label1%20Gene.pathways.label2%22%3E%3Cconstraint%20path%3D%22Gene%22%20op%3D%22LOOKUP%22%20value%3D%22EGFR%22%2F%3E%3C%2Fquery%3E> |
| `targetmine-human-TP53.json` | 200 | 23587 | 2026-12-13T01:27:51Z | <https://targetmine.mizuguchilab.org/targetmine/service/query/results?format=json&query=%3Cquery%20model%3D%22genomic%22%20view%3D%22Gene.primaryIdentifier%20Gene.symbol%20Gene.name%20Gene.pathways.identifier%20Gene.pathways.name%20Gene.pathways.organism.name%20Gene.pathways.label1%20Gene.pathways.label2%22%20sortOrder%3D%22Gene.primaryIdentifier%20ASC%22%3E%3Cconstraint%20path%3D%22Gene%22%20op%3D%22LOOKUP%22%20value%3D%22TP53%22%20extraValue%3D%22H.%20sapiens%22%2F%3E%3C%2Fquery%3E> |
| `targetmine-human-EGFR.json` | 200 | 20577 | 2026-12-13T01:27:54Z | <https://targetmine.mizuguchilab.org/targetmine/service/query/results?format=json&query=%3Cquery%20model%3D%22genomic%22%20view%3D%22Gene.primaryIdentifier%20Gene.symbol%20Gene.name%20Gene.pathways.identifier%20Gene.pathways.name%20Gene.pathways.organism.name%20Gene.pathways.label1%20Gene.pathways.label2%22%20sortOrder%3D%22Gene.primaryIdentifier%20ASC%22%3E%3Cconstraint%20path%3D%22Gene%22%20op%3D%22LOOKUP%22%20value%3D%22EGFR%22%20extraValue%3D%22H.%20sapiens%22%2F%3E%3C%2Fquery%3E> |

The Reactome requests were sent with the header `accept: application/json`.

The TargetMine query is this PathQuery XML, URL-encoded, with `TP53` or `EGFR` as the LOOKUP value. Its view is the `VIEW` array of `plugins/targetmine-search/src/main/java/rone/plugins/TargetMineSearchPlugin.java`, in the same order, and it has no sort order:

```xml
<query model="genomic" view="Gene.primaryIdentifier Gene.symbol Gene.name Gene.pathways.identifier Gene.pathways.name Gene.pathways.organism.name Gene.pathways.label1 Gene.pathways.label2"><constraint path="Gene" op="LOOKUP" value="TP53"/></query>
```

The `.gitattributes` file in this folder turns off line-ending conversion so the stored bodies stay identical to what the services returned.

The two `targetmine-human-*.json` files use the same view, but filter the LOOKUP to human genes and sort by identifier, as the plugin's "with Human Gene Symbols" item does. Their query is:

```xml
<query model="genomic" view="Gene.primaryIdentifier Gene.symbol Gene.name Gene.pathways.identifier Gene.pathways.name Gene.pathways.organism.name Gene.pathways.label1 Gene.pathways.label2" sortOrder="Gene.primaryIdentifier ASC"><constraint path="Gene" op="LOOKUP" value="TP53" extraValue="H. sapiens"/></query>
```

TargetMine expects the short organism name. With `extraValue="Homo sapiens"` the same query returns HTTP 200 with no rows.

## Data-source survey responses (2026-12-13)

Raw response bodies recorded for building new RONE data-source plugins. Every request was sent with the header `User-Agent: RONE/2.0 (Garuda gadget; https://github.com/carlin54/RONE)`, with no authentication and no e-mail address, pausing about a second between requests to the same host. POST bodies are shown under the table. Each file is the body exactly as received.

| File | Method | HTTP status | Bytes | Fetched (UTC) | URL |
|---|---|---|---|---|---|
| `intermine-registry.json` | GET | 200 | 48971 | 2026-12-13T05:51:29Z | <https://registry.intermine.org/service/instances> |
| `intermine-mousemine-version.txt` | GET | 200 | 3 | 2026-12-13T05:51:31Z | <http://www.mousemine.org/mousemine/service/version> |
| `intermine-mousemine-pathways-Trp53.json` | GET | 200 | 7441 | 2026-12-13T05:51:33Z | <http://www.mousemine.org/mousemine/service/query/results?format=json&query=%3Cquery%20model%3D%22genomic%22%20view%3D%22Gene.primaryIdentifier%20Gene.symbol%20Gene.name%20Gene.organism.name%20Gene.pathways.identifier%20Gene.pathways.name%22%3E%3Cconstraint%20path%3D%22Gene%22%20op%3D%22LOOKUP%22%20value%3D%22Trp53%22%2F%3E%3C%2Fquery%3E> |
| `intermine-mousemine-go-Trp53.json` | GET | 200 | 50375 | 2026-12-13T05:51:34Z | <http://www.mousemine.org/mousemine/service/query/results?format=json&query=%3Cquery%20model%3D%22genomic%22%20view%3D%22Gene.primaryIdentifier%20Gene.symbol%20Gene.organism.name%20Gene.goAnnotation.ontologyTerm.identifier%20Gene.goAnnotation.ontologyTerm.name%20Gene.goAnnotation.ontologyTerm.namespace%20Gene.goAnnotation.evidence.code.code%22%3E%3Cconstraint%20path%3D%22Gene%22%20op%3D%22LOOKUP%22%20value%3D%22Trp53%22%2F%3E%3C%2Fquery%3E> |
| `intermine-flymine-version.txt` | GET | 200 | 3 | 2026-12-13T05:51:36Z | <https://www.flymine.org/flymine/service/version> |
| `intermine-flymine-pathways-p53.json` | GET | 200 | 4642 | 2026-12-13T05:51:40Z | <https://www.flymine.org/flymine/service/query/results?format=json&query=%3Cquery%20model%3D%22genomic%22%20view%3D%22Gene.primaryIdentifier%20Gene.symbol%20Gene.name%20Gene.organism.name%20Gene.pathways.identifier%20Gene.pathways.name%22%3E%3Cconstraint%20path%3D%22Gene%22%20op%3D%22LOOKUP%22%20value%3D%22p53%22%2F%3E%3C%2Fquery%3E> |
| `intermine-flymine-go-p53.json` | GET | 200 | 9033 | 2026-12-13T05:59:12Z | <https://www.flymine.org/flymine/service/query/results?format=json&query=%3Cquery%20model%3D%22genomic%22%20view%3D%22Gene.primaryIdentifier%20Gene.symbol%20Gene.organism.name%20Gene.goAnnotation.ontologyTerm.identifier%20Gene.goAnnotation.ontologyTerm.name%20Gene.goAnnotation.ontologyTerm.namespace%20Gene.goAnnotation.evidence.code.code%22%3E%3Cconstraint%20path%3D%22Gene%22%20op%3D%22LOOKUP%22%20value%3D%22p53%22%2F%3E%3C%2Fquery%3E> |
| `intermine-targetmine-version.txt` | GET | 200 | 3 | 2026-12-13T05:51:57Z | <https://targetmine.mizuguchilab.org/targetmine/service/version> |
| `intermine-targetmine-pathways-TP53.json` | GET | 200 | 30019 | 2026-12-13T05:51:59Z | <https://targetmine.mizuguchilab.org/targetmine/service/query/results?format=json&query=%3Cquery%20model%3D%22genomic%22%20view%3D%22Gene.primaryIdentifier%20Gene.symbol%20Gene.name%20Gene.organism.name%20Gene.pathways.identifier%20Gene.pathways.name%22%3E%3Cconstraint%20path%3D%22Gene%22%20op%3D%22LOOKUP%22%20value%3D%22TP53%22%2F%3E%3C%2Fquery%3E> |
| `intermine-targetmine-go-TP53.json` | GET | 200 | 48705 | 2026-12-13T05:52:01Z | <https://targetmine.mizuguchilab.org/targetmine/service/query/results?format=json&query=%3Cquery%20model%3D%22genomic%22%20view%3D%22Gene.primaryIdentifier%20Gene.symbol%20Gene.organism.name%20Gene.goAnnotation.ontologyTerm.identifier%20Gene.goAnnotation.ontologyTerm.name%20Gene.goAnnotation.ontologyTerm.namespace%20Gene.goAnnotation.evidence.code.code%22%3E%3Cconstraint%20path%3D%22Gene%22%20op%3D%22LOOKUP%22%20value%3D%22TP53%22%2F%3E%3C%2Fquery%3E> |
| `ensembl-info-rest.json` | GET | 200 | 19 | 2026-12-13T05:52:02Z | <https://rest.ensembl.org/info/rest?content-type=application/json> |
| `ensembl-lookup-symbols.json` | POST | 200 | 883 | 2026-12-13T05:52:05Z | <https://rest.ensembl.org/lookup/symbol/homo_sapiens> |
| `ensembl-xrefs-TP53.json` | GET | 200 | 71 | 2026-12-13T05:52:07Z | <https://rest.ensembl.org/xrefs/symbol/homo_sapiens/TP53?content-type=application/json> |
| `ensembl-orthologues-TP53.json` | GET | 200 | 48927 | 2026-12-13T05:52:10Z | <https://rest.ensembl.org/homology/symbol/human/TP53?type=orthologues;format=condensed;content-type=application/json> |
| `ensembl-lookup-notfound.json` | GET | 400 | 56 | 2026-12-13T05:52:15Z | <https://rest.ensembl.org/lookup/symbol/homo_sapiens/NOTAGENE123?content-type=application/json> |
| `uniprot-TP53.tsv` | GET | 200 | 11108 | 2026-12-13T05:52:17Z | <https://rest.uniprot.org/uniprotkb/search?query=(gene_exact:TP53)%20AND%20(organism_id:9606)%20AND%20(reviewed:true)&fields=accession,id,gene_primary,protein_name,organism_name,length,cc_function,cc_subcellular_location,cc_disease&format=tsv> |
| `uniprot-EGFR.tsv` | GET | 200 | 6164 | 2026-12-13T05:52:19Z | <https://rest.uniprot.org/uniprotkb/search?query=(gene_exact:EGFR)%20AND%20(organism_id:9606)%20AND%20(reviewed:true)&fields=accession,id,gene_primary,protein_name,organism_name,length,cc_function,cc_subcellular_location,cc_disease&format=tsv> |
| `uniprot-notfound.tsv` | GET | 200 | 131 | 2026-12-13T05:52:25Z | <https://rest.uniprot.org/uniprotkb/search?query=(gene_exact:NOTAGENE123)%20AND%20(organism_id:9606)%20AND%20(reviewed:true)&fields=accession,id,gene_primary,protein_name,organism_name,length,cc_function,cc_subcellular_location,cc_disease&format=tsv> |
| `uniprot-TP53.json` | GET | 200 | 16757 | 2026-12-13T05:52:27Z | <https://rest.uniprot.org/uniprotkb/search?query=(gene_exact:TP53)%20AND%20(organism_id:9606)%20AND%20(reviewed:true)&fields=accession,id,gene_primary,protein_name,organism_name,length,cc_function,cc_subcellular_location,cc_disease&format=json> |
| `gprofiler-gost.json` | POST | 200 | 122484 | 2026-12-13T05:52:29Z | <https://biit.cs.ut.ee/gprofiler/api/gost/profile/> |
| `gprofiler-convert.json` | POST | 200 | 727 | 2026-12-13T05:52:35Z | <https://biit.cs.ut.ee/gprofiler/api/convert/convert/> |
| `string-version.json` | GET | 200 | 84 | 2026-12-13T05:52:36Z | <https://string-db.org/api/json/version> |
| `string-partners.json` | GET | 200 | 5453 | 2026-12-13T05:52:37Z | <https://string-db.org/api/json/interaction_partners?identifiers=TP53%0dEGFR&species=9606&limit=10&caller_identity=RONE_garuda_gadget> |
| `string-enrichment.json` | GET | 200 | 129948 | 2026-12-13T05:52:38Z | <https://string-db.org/api/json/enrichment?identifiers=TP53%0dEGFR%0dBRCA1%0dMYC%0dKRAS&species=9606&caller_identity=RONE_garuda_gadget> |
| `string-notfound.json` | GET | 404 | 586 | 2026-12-13T05:52:42Z | <https://string-db.org/api/json/interaction_partners?identifiers=NOTAGENE123&species=9606&caller_identity=RONE_garuda_gadget> |
| `ncbi-esearch-gene-TP53.json` | GET | 200 | 438 | 2026-12-13T05:52:42Z | <https://eutils.ncbi.nlm.nih.gov/entrez/eutils/esearch.fcgi?db=gene&term=TP53%5Bsym%5D%20AND%20human%5Borgn%5D&retmode=json&tool=RONE> |
| `ncbi-esummary-gene.json` | GET | 200 | 7950 | 2026-12-13T05:52:44Z | <https://eutils.ncbi.nlm.nih.gov/entrez/eutils/esummary.fcgi?db=gene&id=7157,1956&retmode=json&tool=RONE> |
| `ncbi-esearch-gds-TP53.json` | GET | 200 | 618 | 2026-12-13T05:52:46Z | <https://eutils.ncbi.nlm.nih.gov/entrez/eutils/esearch.fcgi?db=gds&term=TP53%5BAll%20Fields%5D%20AND%20%22Homo%20sapiens%22%5BOrganism%5D%20AND%20gse%5BEntry%20Type%5D&retmax=5&retmode=json&tool=RONE> |
| `ncbi-esummary-gds.json` | GET | 200 | 17250 | 2026-12-13T05:52:48Z | <https://eutils.ncbi.nlm.nih.gov/entrez/eutils/esummary.fcgi?db=gds&id=200338497,200312392,200356679,200351517,200336146&retmode=json&tool=RONE> |
| `ncbi-esearch-gene-notfound.json` | GET | 200 | 419 | 2026-12-13T05:52:49Z | <https://eutils.ncbi.nlm.nih.gov/entrez/eutils/esearch.fcgi?db=gene&term=NOTAGENE123%5Bsym%5D%20AND%20human%5Borgn%5D&retmode=json&tool=RONE> |
| `intermine-alliancemine-version.txt` | GET | 200 | 3 | 2026-12-13T05:54:47Z | <https://alliancemine.alliancegenome.org/alliancemine/service/version> |
| `intermine-alliancemine-pathways-TP53.json` | GET | 200 | 30942 | 2026-12-13T05:54:49Z | <https://alliancemine.alliancegenome.org/alliancemine/service/query/results?format=json&query=%3Cquery%20model%3D%22genomic%22%20view%3D%22Gene.primaryIdentifier%20Gene.symbol%20Gene.name%20Gene.organism.name%20Gene.pathways.identifier%20Gene.pathways.name%22%3E%3Cconstraint%20path%3D%22Gene%22%20op%3D%22LOOKUP%22%20value%3D%22TP53%22%2F%3E%3C%2Fquery%3E> |
| `intermine-alliancemine-go-TP53.json` | GET | 200 | 94687 | 2026-12-13T05:54:50Z | <https://alliancemine.alliancegenome.org/alliancemine/service/query/results?format=json&query=%3Cquery%20model%3D%22genomic%22%20view%3D%22Gene.primaryIdentifier%20Gene.symbol%20Gene.organism.name%20Gene.goAnnotation.ontologyTerm.identifier%20Gene.goAnnotation.ontologyTerm.name%20Gene.goAnnotation.ontologyTerm.namespace%20Gene.goAnnotation.evidence.code.code%22%3E%3Cconstraint%20path%3D%22Gene%22%20op%3D%22LOOKUP%22%20value%3D%22TP53%22%2F%3E%3C%2Fquery%3E> |
| `intermine-wormmine-version.txt` | GET | 200 | 3 | 2026-12-13T05:54:51Z | <https://wormmine.alliancegenome.org/wormmine/service/version> |
| `intermine-wormmine-pathways-cep-1.json` | GET | 200 | 437 | 2026-12-13T05:54:53Z | <https://wormmine.alliancegenome.org/wormmine/service/query/results?format=json&query=%3Cquery%20model%3D%22genomic%22%20view%3D%22Gene.primaryIdentifier%20Gene.symbol%20Gene.name%20Gene.organism.name%20Gene.pathways.identifier%20Gene.pathways.name%22%3E%3Cconstraint%20path%3D%22Gene%22%20op%3D%22LOOKUP%22%20value%3D%22cep-1%22%2F%3E%3C%2Fquery%3E> |
| `intermine-wormmine-go-cep-1.json` | GET | 200 | 4439 | 2026-12-13T05:54:55Z | <https://wormmine.alliancegenome.org/wormmine/service/query/results?format=json&query=%3Cquery%20model%3D%22genomic%22%20view%3D%22Gene.primaryIdentifier%20Gene.symbol%20Gene.organism.name%20Gene.goAnnotation.ontologyTerm.identifier%20Gene.goAnnotation.ontologyTerm.name%20Gene.goAnnotation.ontologyTerm.namespace%20Gene.goAnnotation.evidence.code.code%22%3E%3Cconstraint%20path%3D%22Gene%22%20op%3D%22LOOKUP%22%20value%3D%22cep-1%22%2F%3E%3C%2Fquery%3E> |
| `intermine-yeastmine-version.txt` | GET | 200 | 3 | 2026-12-13T05:54:55Z | <https://yeastmine.alliancegenome.org/yeastmine/service/version> |
| `intermine-yeastmine-pathways-RAD9.json` | GET | 200 | 444 | 2026-12-13T05:54:57Z | <https://yeastmine.alliancegenome.org/yeastmine/service/query/results?format=json&query=%3Cquery%20model%3D%22genomic%22%20view%3D%22Gene.primaryIdentifier%20Gene.symbol%20Gene.name%20Gene.organism.name%20Gene.pathways.identifier%20Gene.pathways.name%22%3E%3Cconstraint%20path%3D%22Gene%22%20op%3D%22LOOKUP%22%20value%3D%22RAD9%22%2F%3E%3C%2Fquery%3E> |
| `intermine-yeastmine-go-RAD9.json` | GET | 200 | 5637 | 2026-12-13T05:54:58Z | <https://yeastmine.alliancegenome.org/yeastmine/service/query/results?format=json&query=%3Cquery%20model%3D%22genomic%22%20view%3D%22Gene.primaryIdentifier%20Gene.symbol%20Gene.organism.name%20Gene.goAnnotation.ontologyTerm.identifier%20Gene.goAnnotation.ontologyTerm.name%20Gene.goAnnotation.ontologyTerm.namespace%20Gene.goAnnotation.evidence.code.code%22%3E%3Cconstraint%20path%3D%22Gene%22%20op%3D%22LOOKUP%22%20value%3D%22RAD9%22%2F%3E%3C%2Fquery%3E> |
| `intermine-humanmine-version.txt` | GET | 200 | 3 | 2026-12-13T05:58:57Z | <https://www.humanmine.org/humanmine/service/version> |
| `intermine-humanmine-pathways-TP53.json` | GET | 200 | 10277 | 2026-12-13T05:58:43Z | <https://www.humanmine.org/humanmine/service/query/results?format=json&query=%3Cquery%20model%3D%22genomic%22%20view%3D%22Gene.primaryIdentifier%20Gene.symbol%20Gene.name%20Gene.organism.name%20Gene.pathways.identifier%20Gene.pathways.name%22%3E%3Cconstraint%20path%3D%22Gene%22%20op%3D%22LOOKUP%22%20value%3D%22TP53%22%2F%3E%3C%2Fquery%3E> |
| `intermine-humanmine-go-TP53.json` | GET | 200 | 24556 | 2026-12-13T05:56:32Z | <https://www.humanmine.org/humanmine/service/query/results?format=json&query=%3Cquery%20model%3D%22genomic%22%20view%3D%22Gene.primaryIdentifier%20Gene.symbol%20Gene.organism.name%20Gene.goAnnotation.ontologyTerm.identifier%20Gene.goAnnotation.ontologyTerm.name%20Gene.goAnnotation.ontologyTerm.namespace%20Gene.goAnnotation.evidence.code.code%22%3E%3Cconstraint%20path%3D%22Gene%22%20op%3D%22LOOKUP%22%20value%3D%22TP53%22%2F%3E%3C%2Fquery%3E> |
| `intermine-faangmine-version.txt` | GET | 200 | 3 | 2026-12-13T05:56:41Z | <https://faangmine.rnet.missouri.edu/faangmine/service/version> |
| `intermine-faangmine-pathways-TP53.json` | GET | 200 | 94716 | 2026-12-13T05:56:46Z | <https://faangmine.rnet.missouri.edu/faangmine/service/query/results?format=json&query=%3Cquery%20model%3D%22genomic%22%20view%3D%22Gene.primaryIdentifier%20Gene.symbol%20Gene.name%20Gene.organism.name%20Gene.pathways.identifier%20Gene.pathways.name%22%3E%3Cconstraint%20path%3D%22Gene%22%20op%3D%22LOOKUP%22%20value%3D%22TP53%22%2F%3E%3C%2Fquery%3E> |
| `intermine-faangmine-go-TP53.json` | GET | 200 | 231921 | 2026-12-13T05:56:48Z | <https://faangmine.rnet.missouri.edu/faangmine/service/query/results?format=json&query=%3Cquery%20model%3D%22genomic%22%20view%3D%22Gene.primaryIdentifier%20Gene.symbol%20Gene.organism.name%20Gene.goAnnotation.ontologyTerm.identifier%20Gene.goAnnotation.ontologyTerm.name%20Gene.goAnnotation.ontologyTerm.namespace%20Gene.goAnnotation.evidence.code.code%22%3E%3Cconstraint%20path%3D%22Gene%22%20op%3D%22LOOKUP%22%20value%3D%22TP53%22%2F%3E%3C%2Fquery%3E> |

POST bodies (all sent with `Content-Type: application/json`; Ensembl also with `Accept: application/json`):

- `ensembl-lookup-symbols.json`: `{"symbols":["TP53","EGFR","NOTAGENE123"]}`
- `gprofiler-gost.json`: `{"organism":"hsapiens","query":["TP53","EGFR","BRCA1","MYC","KRAS"],"user_threshold":0.05,"all_results":false,"ordered":false,"no_evidences":false}`
- `gprofiler-convert.json`: `{"organism":"hsapiens","target":"ENSG","query":["TP53","EGFR","NOTAGENE123"]}`

UniProt response headers:

- `uniprot-TP53.tsv`: `X-Total-Results: 1`
- `uniprot-EGFR.tsv`: `X-Total-Results: 1`
- `uniprot-notfound.tsv`: `X-Total-Results: 0`
- `uniprot-TP53.json`: `X-Total-Results: 1`

InterMine queries are this PathQuery XML, URL-encoded into `query=`, with the gene in `value`. The pathways view is `Gene.primaryIdentifier Gene.symbol Gene.name Gene.organism.name Gene.pathways.identifier Gene.pathways.name`; the GO view is `Gene.primaryIdentifier Gene.symbol Gene.organism.name Gene.goAnnotation.ontologyTerm.identifier Gene.goAnnotation.ontologyTerm.name Gene.goAnnotation.ontologyTerm.namespace Gene.goAnnotation.evidence.code.code`.

```xml
<query model="genomic" view="…"><constraint path="Gene" op="LOOKUP" value="TP53"/></query>
```

Notes:

- The InterMine registry lists AllianceMine, FAANGMine, FlyMine, HymenopteraMine, MaizeMine, MouseMine, OakMine, RepetDB, TargetMine and WheatMine. HumanMine, RatMine, ZebrafishMine, WormMine and YeastMine are not in it. WormMine and YeastMine were taken from the Alliance-hosted service roots that the AllianceMine entry points to (`wormmine.alliancegenome.org`, `yeastmine.alliancegenome.org`), and HumanMine from `www.humanmine.org`. OakMine, RepetDB and WheatMine sit behind a bot challenge page and were not queried.
- FlyMine and HumanMine reset or timed out some TLS connections; those requests were retried and the table shows the successful attempt.
