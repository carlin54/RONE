package rone.plugins;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.List;

import org.junit.jupiter.api.Test;

import rone.plugins.GProfilerSearchPlugin.ConvertSearch;
import rone.plugins.GProfilerSearchPlugin.GostSearch;

/** Parses g:Profiler answers recorded live on 2026-12-13 (TP53, EGFR, BRCA1, MYC, KRAS). */
class GProfilerLiveResponseTest {

	@Test
	void gost() throws IOException {
		List<Object[]> rows = GostSearch.parse(StubServer.live("gprofiler-gost.json"));
		assertThat(rows).hasSize(207);
		Object[] top = rows.get(0);
		assertThat(top).hasSize(GostSearch.COLUMNS.length).doesNotContainNull();
		assertThat(top[0]).isEqualTo("KEGG");
		assertThat(top[1]).isEqualTo("KEGG:05224");
		assertThat(top[2]).isEqualTo("Breast cancer");
		assertThat(Double.parseDouble((String) top[3])).isLessThan(1e-7);
		assertThat(top[9]).isEqualTo("TP53, EGFR, BRCA1, MYC, KRAS");
		for (Object[] r : rows) {
			assertThat((String) r[9]).as("genes in %s", r[1]).isNotEmpty();
			assertThat(((String) r[9]).split(", ")).hasSize(Integer.parseInt((String) r[6]));
		}
	}

	@Test
	void convert() throws IOException {
		List<Object[]> rows = ConvertSearch.parse(StubServer.live("gprofiler-convert.json"));
		assertThat(rows).hasSize(2);
		assertThat(rows.get(0)).containsExactly("TP53", "ENSG00000141510", "TP53", "tumor protein p53",
				"DBASS5,ENTREZGENE,GENECARDS,HGNC,UNIPROT_GN,WIKIGENE");
		assertThat(rows.get(1)[1]).isEqualTo("ENSG00000146648");
	}
}
