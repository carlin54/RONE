package rone.plugins;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.List;

import org.junit.jupiter.api.Test;

import rone.plugins.UniProtSearchPlugin.UniProtSearch;

/** Parses UniProt answers recorded live on 2026-12-13 with the plugin's query and fields. */
class UniProtLiveResponseTest {

	@Test
	void tp53() throws IOException {
		List<Object[]> rows = UniProtSearch.parse("TP53", StubServer.live("uniprot-TP53.tsv"));
		assertThat(rows).hasSize(1);
		Object[] r = rows.get(0);
		assertThat(r).hasSize(UniProtSearch.COLUMNS.length).doesNotContainNull();
		assertThat(r[1]).isEqualTo("P04637");
		assertThat(r[2]).isEqualTo("P53_HUMAN");
		assertThat(r[3]).isEqualTo("TP53");
		assertThat((String) r[4]).startsWith("Cellular tumor antigen p53");
		assertThat((String) r[5]).startsWith("Homo sapiens");
		assertThat(r[6]).isEqualTo("393");
		assertThat((String) r[7]).isNotEmpty().doesNotContain("FUNCTION:").doesNotContain("{ECO:");
		assertThat((String) r[9]).containsIgnoringCase("Li-Fraumeni").doesNotContain("{ECO:");
	}

	@Test
	void egfr() throws IOException {
		Object[] r = UniProtSearch.parse("EGFR", StubServer.live("uniprot-EGFR.tsv")).get(0);
		assertThat(r[1]).isEqualTo("P00533");
		assertThat(r[2]).isEqualTo("EGFR_HUMAN");
	}

	@Test
	void unknownGeneIsHeaderOnly() throws IOException {
		assertThat(UniProtSearch.parse("NOTAGENE123", StubServer.live("uniprot-notfound.tsv"))).isEmpty();
	}

	@Test
	void liveHeaderMatchesTheFieldsAsked() throws IOException {
		String header = StubServer.live("uniprot-TP53.tsv").split("\n")[0].replace("\r", "");
		assertThat(header.split("\t")).containsExactly(UniProtSearch.HEADERS);
	}
}
