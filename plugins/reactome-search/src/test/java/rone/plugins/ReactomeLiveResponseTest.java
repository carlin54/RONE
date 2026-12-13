package rone.plugins;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import rone.plugins.ReactomeSearchPlugin.ReactomeSearch;

/**
 * Parses whole responses recorded from the live Reactome Analysis Service (release 98)
 * on 2026-12-13 (doc/live-fixtures). If Reactome changes its format, re-record them.
 */
class ReactomeLiveResponseTest {

	@ParameterizedTest
	@CsvSource({ "EGFR, 78", "TP53, 180" })
	void parsesTheRecordedResponse(String gene, int pathways) throws IOException {
		String body = new String(Files.readAllBytes(Paths.get("../../doc/live-fixtures/reactome-" + gene + ".json")),
				StandardCharsets.UTF_8);
		ReactomeSearch.Page page = ReactomeSearch.parse(gene, body);
		assertThat(page.pathwaysFound).isEqualTo(pathways);
		assertThat(page.rows).hasSize(pathways);
		for (Object[] row : page.rows) {
			assertThat(row).hasSize(ReactomeSearch.COLUMNS.length).doesNotContainNull();
			assertThat(row[0]).isEqualTo(gene);
			assertThat((String) row[3]).startsWith("R-");
			assertThat(Double.parseDouble((String) row[7])).isBetween(0.0, 1.0);
		}
		assertThat(page.rows).extracting(r -> r[1]).contains("Homo sapiens");
	}
}
