package rone.plugins;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.List;

import org.junit.jupiter.api.Test;

import rone.plugins.StringSearchPlugin.StringEnrichmentSearch;
import rone.plugins.StringSearchPlugin.StringPartnersSearch;
import rone.plugins.StringSearchPlugin.StringSearch;

/** Parses STRING 12.5 answers recorded live on 2026-12-13. */
class StringLiveResponseTest {

	@Test
	void partners() throws IOException {
		List<Object[]> rows = StringPartnersSearch.parse(StubServer.live("string-partners.json"));
		assertThat(rows).hasSize(20);
		assertThat(rows).extracting(r -> r[0]).containsOnly("TP53", "EGFR");
		assertThat(rows.get(0)).containsExactly("TP53", "SIRT1", "0.999", "0.999", "0.9", "0.886", "0", "0", "0", "0",
				"9606.ENSP00000269305", "9606.ENSP00000212015");
	}

	@Test
	void enrichment() throws IOException {
		List<Object[]> rows = StringEnrichmentSearch.parse(StubServer.live("string-enrichment.json"));
		assertThat(rows).hasSize(402);
		assertThat(rows.get(0)).containsExactly("Process", "GO:0009314", "Response to radiation", "5", "445", "5.75E-9",
				"0.0000709", "KRAS, TP53, EGFR, BRCA1, MYC");
	}

	@Test
	void unknownGeneAnswerCountsAsNotFound() throws IOException {
		WebClient.Response r = new WebClient.Response("u", 404, StubServer.live("string-notfound.json"));
		assertThat(StringSearch.isNotFound(r)).isTrue();
	}
}
