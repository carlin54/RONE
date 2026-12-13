package rone.plugins;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import rone.plugins.TargetMineSearchPlugin.TargetMineSearch;

/**
 * Parses whole responses recorded from the live TargetMine service on 2026-12-13
 * (doc/live-fixtures). If TargetMine changes its format, re-record them and this shows how.
 */
class TargetMineLiveResponseTest {

	static String live(String name) throws IOException {
		Path p = Paths.get("../../doc/live-fixtures", name);
		return new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
	}

	@ParameterizedTest
	@CsvSource({ "TP53, 290", "EGFR, 332", "human-TP53, 189", "human-EGFR, 144" })
	void parsesTheRecordedResponse(String file, int rows) throws IOException {
		String gene = file.replace("human-", "");
		String body = live("targetmine-" + file + ".json");
		JSONArray views = new JSONObject(body).getJSONArray("views");
		assertThat(views.toList()).as("the recording must use the plugin's view")
				.containsExactly((Object[]) TargetMineSearch.VIEW);

		List<Object[]> parsed = TargetMineSearch.parse(body);
		assertThat(parsed).hasSize(rows);
		for (Object[] row : parsed) {
			assertThat(row).hasSize(TargetMineSearch.COLUMNS.length).doesNotContainNull();
			assertThat(((String) row[1]).toUpperCase()).isEqualTo(gene);
		}
		if (file.startsWith("human-")) {
			// extraValue="H. sapiens" keeps human genes only.
			assertThat(parsed).extracting(r -> r[5]).containsOnly("Homo sapiens");
		} else {
			// A plain LOOKUP matches the symbol in every organism TargetMine holds.
			assertThat(parsed).extracting(r -> r[5]).contains("Homo sapiens", "Rattus norvegicus");
		}
	}
}
