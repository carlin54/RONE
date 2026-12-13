package rone.plugins;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

import rone.plugins.EnsemblSearchPlugin.EnsemblSearch;

/** Parses the Ensembl POST /lookup/symbol answer recorded live on 2026-12-13. */
class EnsemblLiveResponseTest {

	@Test
	void lookupOfTwoGenesAndOneUnknown() throws IOException {
		List<Object[]> rows = EnsemblSearch.parse(Arrays.asList("TP53", "EGFR", "NOTAGENE123"),
				StubServer.live("ensembl-lookup-symbols.json"));
		assertThat(rows).hasSize(2);
		assertThat(rows.get(0)).containsExactly("TP53", "ENSG00000141510", "TP53", "protein_coding", "tumor protein p53",
				"17", "7661779", "7687546", "-", "GRCh38", "homo_sapiens");
		assertThat(rows.get(1)[1]).isEqualTo("ENSG00000146648");
		assertThat(rows.get(1)[5]).isEqualTo("7");
		assertThat(rows.get(1)[8]).isEqualTo("+");
	}
}
