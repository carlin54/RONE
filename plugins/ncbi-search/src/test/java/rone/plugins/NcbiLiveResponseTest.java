package rone.plugins;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.List;

import org.junit.jupiter.api.Test;

import rone.plugins.NcbiSearchPlugin.EutilsSearch;
import rone.plugins.NcbiSearchPlugin.GeneSearch;
import rone.plugins.NcbiSearchPlugin.GeoSearch;

/** Parses NCBI E-utilities answers recorded live on 2026-12-13. */
class NcbiLiveResponseTest {

	@Test
	void geneSearchAndSummary() throws IOException {
		assertThat(EutilsSearch.ids(StubServer.live("ncbi-esearch-gene-TP53.json"))).containsExactly("7157");
		List<Object[]> rows = GeneSearch.parse("TP53", StubServer.live("ncbi-esummary-gene.json"));
		assertThat(rows).hasSize(2);
		assertThat(rows.get(0)).containsExactly("TP53", "7157", "TP53", "tumor protein p53", "17", "17p13.1",
				"BCC7, BMFS5, LFS1, P53, TRP53", "Homo sapiens", rows.get(0)[8]);
		assertThat((String) rows.get(0)[8]).containsIgnoringCase("tumor");
		assertThat(rows.get(1)[1]).isEqualTo("1956");
		assertThat(rows.get(1)[2]).isEqualTo("EGFR");
	}

	@Test
	void unknownGeneHasNoIds() throws IOException {
		assertThat(EutilsSearch.ids(StubServer.live("ncbi-esearch-gene-notfound.json"))).isEmpty();
	}

	@Test
	void geoSearchAndSummary() throws IOException {
		assertThat(EutilsSearch.ids(StubServer.live("ncbi-esearch-gds-TP53.json"))).hasSize(5);
		List<Object[]> rows = GeoSearch.parse("TP53", StubServer.live("ncbi-esummary-gds.json"));
		assertThat(rows).hasSize(5);
		assertThat(rows).extracting(r -> (String) r[1]).allMatch(a -> a.startsWith("GSE"));
		assertThat(rows.get(0)[1]).isEqualTo("GSE338497");
		assertThat(rows.get(0)[5]).isEqualTo("GPL30173");
		assertThat(rows.get(0)[6]).isEqualTo("Homo sapiens");
		assertThat(rows.get(0)[8]).isEqualTo("");
	}
}
