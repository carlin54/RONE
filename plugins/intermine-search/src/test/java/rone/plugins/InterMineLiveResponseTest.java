package rone.plugins;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.List;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import rone.plugins.InterMineSearchPlugin.InterMineSearch;

/**
 * Parses the responses recorded from each live mine on 2026-12-13 (doc/live-fixtures), which
 * used the plugin's own views.
 */
class InterMineLiveResponseTest {

	@ParameterizedTest
	@CsvSource({
			"intermine-humanmine-pathways-TP53.json, 6, 91, TP53",
			"intermine-humanmine-go-TP53.json, 7, 209, TP53",
			"intermine-mousemine-pathways-Trp53.json, 6, 51, Trp53",
			"intermine-mousemine-go-Trp53.json, 7, 388, Trp53",
			"intermine-flymine-pathways-p53.json, 6, 39, p53",
			"intermine-flymine-go-p53.json, 7, 63, p53",
			"intermine-alliancemine-pathways-TP53.json, 6, 289, ",
			"intermine-alliancemine-go-TP53.json, 7, 785, ",
			"intermine-wormmine-go-cep-1.json, 7, 29, cep-1",
			"intermine-yeastmine-go-RAD9.json, 7, 41, RAD9",
			"intermine-wormmine-pathways-cep-1.json, 6, 0, ",
			"intermine-yeastmine-pathways-RAD9.json, 6, 0, " })
	void parsesLiveResponse(String file, int width, int rows, String symbol) throws IOException {
		String json = StubServer.live(file);
		org.json.JSONArray views = new org.json.JSONObject(json).getJSONArray("views");
		InterMineSearchPlugin.Query query = width == 6 ? InterMineSearchPlugin.Query.PATHWAYS : InterMineSearchPlugin.Query.GO;
		assertThat(views.toList()).as("recorded with the plugin's view").containsExactly((Object[]) query.view);
		List<Object[]> parsed = InterMineSearch.parse(width, StubServer.live(file));
		assertThat(parsed).hasSize(rows);
		for (Object[] row : parsed) {
			assertThat(row).hasSize(width).doesNotContainNull();
			if (symbol != null) {
				assertThat((String) row[1]).isEqualToIgnoringCase(symbol);
			}
		}
	}

	@ParameterizedTest
	@CsvSource({ "humanmine, Homo sapiens", "mousemine, Mus musculus/domesticus", "flymine, Drosophila melanogaster" })
	void singleOrganismMinesNeedNoOrganismConstraint(String mine, String organism) throws IOException {
		String file = mine.equals("humanmine") ? "intermine-humanmine-go-TP53.json"
				: mine.equals("mousemine") ? "intermine-mousemine-go-Trp53.json" : "intermine-flymine-go-p53.json";
		assertThat(InterMineSearch.parse(7, StubServer.live(file))).extracting(r -> r[2]).containsOnly(organism);
		assertThat(InterMineSearchPlugin.MINES.stream().filter(m -> m.id.equals(mine)).findFirst().get().organism)
				.isNull();
	}

	@ParameterizedTest
	@CsvSource({ "Rattus norvegicus", "Danio rerio" })
	void allianceMineHoldsTheOrganismsItIsUsedFor(String organism) throws IOException {
		assertThat(InterMineSearch.parse(6, StubServer.live("intermine-alliancemine-pathways-TP53.json")))
				.extracting(r -> r[3]).contains(organism);
	}
}
