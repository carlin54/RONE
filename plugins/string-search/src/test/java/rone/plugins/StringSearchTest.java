package rone.plugins;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.util.List;

import org.json.JSONException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import rone.plugins.StringSearchPlugin.StringEnrichmentSearch;
import rone.plugins.StringSearchPlugin.StringPartnersSearch;
import rone.plugins.StringSearchPlugin.StringSearchExtension;
import rone.plugins.StubServer.Reply;

class StringSearchTest {

	static final String PARTNERS = "[{\"stringId_A\":\"9606.ENSP00000269305\",\"stringId_B\":\"9606.ENSP00000258149\","
			+ "\"preferredName_A\":\"TP53\",\"preferredName_B\":\"MDM2\",\"ncbiTaxonId\":9606,\"score\":0.999,"
			+ "\"nscore\":0,\"fscore\":0,\"pscore\":0,\"ascore\":0.16,\"escore\":0.999,\"dscore\":0.9,\"tscore\":0.999}]";

	static final String ENRICHMENT = "[{\"category\":\"Process\",\"term\":\"GO:0008283\",\"number_of_genes\":3,"
			+ "\"number_of_genes_in_background\":1500,\"ncbiTaxonId\":9606,\"inputGenes\":[\"9606.A\",\"9606.B\"],"
			+ "\"preferredNames\":[\"TP53\",\"EGFR\",\"MYC\"],\"p_value\":1.2e-05,\"fdr\":0.003,"
			+ "\"description\":\"Cell population proliferation\"}]";

	private StubServer server;

	@BeforeEach
	void start() throws IOException {
		server = new StubServer();
	}

	@AfterEach
	void stop() {
		server.close();
	}

	@Test
	void parsesPartners() {
		List<Object[]> rows = StringPartnersSearch.parse(PARTNERS);
		assertThat(rows).hasSize(1);
		assertThat(rows.get(0)).containsExactly("TP53", "MDM2", "0.999", "0.999", "0.9", "0.999", "0.16", "0", "0", "0",
				"9606.ENSP00000269305", "9606.ENSP00000258149");
	}

	@Test
	void parsesEnrichment() {
		List<Object[]> rows = StringEnrichmentSearch.parse(ENRICHMENT);
		assertThat(rows.get(0)).containsExactly("Process", "GO:0008283", "Cell population proliferation", "3", "1500",
				"0.000012", "0.003", "TP53, EGFR, MYC");
	}

	@Test
	void anErrorObjectIsAnError() {
		assertThatThrownBy(() -> StringPartnersSearch.parse("{\"Error\":\"species unknown\"}"))
				.isInstanceOf(JSONException.class).hasMessageContaining("species unknown");
		assertThatThrownBy(() -> StringEnrichmentSearch.parse("{\"Error\":\"too many\"}"))
				.hasMessageContaining("too many");
	}

	@Test
	void partnersRequestNamesSpeciesLimitAndCaller() {
		server.handle(r -> Reply.json(PARTNERS));
		StringPartnersSearch s = new StringPartnersSearch(Species.HUMAN, StubServer.client(), server.url());
		assertThat(s.getSearchResults(new Object[] { "TP53", null, "EGFR" })).hasSize(1);
		StubServer.Request r = server.requests().get(0);
		assertThat(r.path).isEqualTo("/api/json/interaction_partners");
		assertThat(r.query).contains("identifiers=TP53\rEGFR").contains("species=9606").contains("limit=10")
				.contains("caller_identity=RONE_garuda_gadget");
	}

	@Test
	void enrichmentSendsTheWholeSelectionInOneRequest() {
		server.handle(r -> Reply.json(ENRICHMENT));
		StringEnrichmentSearch s = new StringEnrichmentSearch(Species.MOUSE, StubServer.client(), server.url() + "/");
		assertThat(s.getMaximumSearchSize()).isGreaterThan(10_000);
		s.getSearchResults(new Object[] { "Trp53", "Egfr", "Myc" });
		assertThat(server.requests()).hasSize(1);
		assertThat(server.requests().get(0).path).isEqualTo("/api/json/enrichment");
		assertThat(server.requests().get(0).query).contains("species=10090").contains("Trp53\rEgfr\rMyc");
	}

	@Test
	void partnersAreBatched() {
		assertThat(new StringPartnersSearch(Species.HUMAN, StubServer.client(), server.url()).getMaximumSearchSize())
				.isEqualTo(50);
	}

	@Test
	void unknownIdentifiersMeanNoResults() {
		server.handle(r -> Reply.status(400, "{\"Error\":\"not found\",\"ErrorMessage\":\"identifiers not found\"}"));
		assertThat(new StringPartnersSearch(Species.HUMAN, StubServer.client(), server.url())
				.getSearchResults(new Object[] { "NOPE" })).isEmpty();
		assertThat(new StringEnrichmentSearch(Species.HUMAN, StubServer.client(), server.url())
				.getSearchResults(new Object[] { "NOPE" })).isEmpty();
		server.handle(r -> Reply.json("[]"));
		assertThat(new StringPartnersSearch(Species.HUMAN, StubServer.client(), server.url())
				.getSearchResults(new Object[] { "NOPE" })).isEmpty();
	}

	@Test
	void otherFailuresAreReported() {
		server.handle(r -> Reply.status(400, "{\"Error\":\"bad species\"}"));
		assertThatThrownBy(() -> new StringPartnersSearch(Species.RAT, StubServer.client(), server.url())
				.getSearchResults(new Object[] { "Tp53" })).hasMessageContaining("STRING partner search failed");
	}

	@Test
	void emptySelectionSendsNothing() {
		assertThat(new StringEnrichmentSearch(Species.HUMAN, StubServer.client(), server.url())
				.getSearchResults(new Object[] { " " })).isEmpty();
		assertThat(server.requests()).isEmpty();
	}

	@Test
	void menuHasBothSearchesForEverySpecies() {
		assertThat(MenuProbe.itemNames(new StringSearchExtension().getMenu())).containsExactly(
				"plugin:string:partners:human", "plugin:string:partners:mouse", "plugin:string:partners:rat",
				"plugin:string:enrichment:human", "plugin:string:enrichment:mouse", "plugin:string:enrichment:rat");
		List<Search> started = MenuProbe.click(new StringSearchExtension(), "plugin:string:enrichment:rat", "Tp53");
		assertThat(started.get(0)).isInstanceOf(StringEnrichmentSearch.class);
		assertThat(((StringEnrichmentSearch) started.get(0)).getSpecies()).isEqualTo(Species.RAT);
	}
}
