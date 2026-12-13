# Live API fixtures

Raw response bodies from the public Reactome and TargetMine services, saved byte for byte with no reformatting. They are used as realistic data for the manual's screenshots. Each was fetched with a plain GET, with no authentication.

| File | HTTP status | Bytes | Fetched (UTC) | URL |
|---|---|---|---|---|
| `reactome-EGFR.json` | 200 | 32130 | 2026-12-13T01:19:42Z | <https://reactome.org/AnalysisService/identifier/EGFR?interactors=false&pageSize=500&page=1&sortBy=ENTITIES_PVALUE&order=ASC&resource=TOTAL&pValue=1&includeDisease=true> |
| `reactome-TP53.json` | 200 | 74024 | 2026-12-13T01:19:49Z | <https://reactome.org/AnalysisService/identifier/TP53?interactors=false&pageSize=500&page=1&sortBy=ENTITIES_PVALUE&order=ASC&resource=TOTAL&pValue=1&includeDisease=true> |
| `targetmine-TP53.json` | 200 | 37129 | 2026-12-13T01:19:56Z | <https://targetmine.mizuguchilab.org/targetmine/service/query/results?format=json&query=%3Cquery%20model%3D%22genomic%22%20view%3D%22Gene.primaryIdentifier%20Gene.symbol%20Gene.name%20Gene.organism.name%20Gene.pathways.identifier%20Gene.pathways.name%20Gene.pathways.dataSets.name%20Gene.pathways.label1%22%20sortOrder%3D%22Gene.primaryIdentifier%20asc%22%3E%3Cconstraint%20path%3D%22Gene%22%20op%3D%22LOOKUP%22%20value%3D%22TP53%22%2F%3E%3C%2Fquery%3E> |
| `targetmine-EGFR.json` | 200 | 47521 | 2026-12-13T01:19:59Z | <https://targetmine.mizuguchilab.org/targetmine/service/query/results?format=json&query=%3Cquery%20model%3D%22genomic%22%20view%3D%22Gene.primaryIdentifier%20Gene.symbol%20Gene.name%20Gene.organism.name%20Gene.pathways.identifier%20Gene.pathways.name%20Gene.pathways.dataSets.name%20Gene.pathways.label1%22%20sortOrder%3D%22Gene.primaryIdentifier%20asc%22%3E%3Cconstraint%20path%3D%22Gene%22%20op%3D%22LOOKUP%22%20value%3D%22EGFR%22%2F%3E%3C%2Fquery%3E> |

The Reactome requests were sent with the header `accept: application/json`.

The TargetMine query is this PathQuery XML, URL-encoded, with `TP53` or `EGFR` as the LOOKUP value:

```xml
<query model="genomic" view="Gene.primaryIdentifier Gene.symbol Gene.name Gene.organism.name Gene.pathways.identifier Gene.pathways.name Gene.pathways.dataSets.name Gene.pathways.label1" sortOrder="Gene.primaryIdentifier asc"><constraint path="Gene" op="LOOKUP" value="TP53"/></query>
```

The `.gitattributes` file in this folder turns off line-ending conversion so the stored bodies stay identical to what the services returned.
