package rone.plugins;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;

import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import rone.plugins.EnsemblSearchPlugin.EnsemblSearch;
import rone.plugins.EnsemblSearchPlugin.EnsemblSearchExtension;
import rone.plugins.StubServer.Reply;

class EnsemblSearchTest {

	static final String ANSWER = "{\"TP53\":{\"id\":\"ENSG00000141510\",\"display_name\":\"TP53\",\"biotype\":\"protein_coding\","
			+ "\"description\":\"tumor protein p53 [Source:HGNC Symbol;Acc:HGNC:11998]\",\"seq_region_name\":\"17\","
			+ "\"start\":7661779,\"end\":7687538,\"strand\":-1,\"assembly_name\":\"GRCh38\",\"species\":\"homo_sapiens\"},"
			+ "\"EGFR\":{\"id\":\"ENSG00000146648\",\"display_name\":\"EGFR\",\"biotype\":\"protein_coding\","
			+ "\"description\":null,\"seq_region_name\":\"7\",\"start\":55019017,\"end\":55211628,\"strand\":1,"
			+ "\"assembly_name\":\"GRCh38\",\"species\":\"homo_sapiens\"}}";

	private StubServer server;

	@BeforeEach
	void start() throws IOException {
		server = new StubServer();
	}

	@AfterEach
	void stop() {
		server.close();
	}

	private EnsemblSearch search(Species species) {
		return new EnsemblSearch(species, StubServer.client(), server.url());
	}

	@Test
	void parsesInTheOrderAskedAndSkipsUnknownSymbols() {
		List<Object[]> rows = EnsemblSearch.parse(Arrays.asList("EGFR", "NOPE", "TP53"), ANSWER);
		assertThat(rows).hasSize(2);
		assertThat(rows.get(0)[0]).isEqualTo("EGFR");
		assertThat(rows.get(0)[4]).isEqualTo("");
		assertThat(rows.get(0)[8]).isEqualTo("+");
		assertThat(rows.get(1)).containsExactly("TP53", "ENSG00000141510", "TP53", "protein_coding", "tumor protein p53",
				"17", "7661779", "7687538", "-", "GRCh38", "homo_sapiens");
	}

	@Test
	void matchesKeysWhoseCaseDiffers() {
		List<Object[]> rows = EnsemblSearch.parse(Arrays.asList("tp53"), ANSWER);
		assertThat(rows).hasSize(1);
		assertThat(rows.get(0)[0]).isEqualTo("tp53");
		assertThat(rows.get(0)[1]).isEqualTo("ENSG00000141510");
	}

	@Test
	void emptyAnswerMeansNoResults() {
		assertThat(EnsemblSearch.parse(Arrays.asList("NOPE"), "{}")).isEmpty();
	}

	@Test
	void postsTheSymbolsAsJsonToTheSpeciesEndpoint() {
		server.handle(r -> Reply.json(ANSWER));
		List<Object[]> rows = search(Species.HUMAN).getSearchResults(new Object[] { "TP53", "", null, "EGFR" });
		assertThat(rows).hasSize(2);
		assertThat(server.requests()).hasSize(1);
		StubServer.Request r = server.requests().get(0);
		assertThat(r.method).isEqualTo("POST");
		assertThat(r.path).isEqualTo("/lookup/symbol/homo_sapiens");
		assertThat(r.contentType).startsWith("application/json");
		assertThat(new JSONObject(r.body).getJSONArray("symbols").toList()).containsExactly("TP53", "EGFR");
	}

	@Test
	void speciesPickTheEndpoint() {
		server.handle(r -> Reply.json("{}"));
		search(Species.MOUSE).getSearchResults(new Object[] { "Trp53" });
		search(Species.RAT).getSearchResults(new Object[] { "Tp53" });
		assertThat(server.requests()).extracting(r -> r.path).containsExactly("/lookup/symbol/mus_musculus",
				"/lookup/symbol/rattus_norvegicus");
	}

	@Test
	void nothingToAskSendsNothing() {
		assertThat(search(Species.HUMAN).getSearchResults(new Object[] { " ", null })).isEmpty();
		assertThat(server.requests()).isEmpty();
	}

	@Test
	void serverErrorIsReported() {
		server.handle(r -> Reply.status(400, "{\"error\":\"Cannot find species\"}"));
		assertThatThrownBy(() -> search(Species.HUMAN).getSearchResults(new Object[] { "TP53" }))
				.hasMessageContaining("Ensembl search for 1 gene(s) failed").hasMessageContaining("Cannot find species");
	}

	@Test
	void batchesUpToEnsemblsLimit() {
		assertThat(search(Species.HUMAN).getMaximumSearchSize()).isEqualTo(1000);
		assertThat(search(Species.HUMAN).getThreadPoolSize()).isEqualTo(1);
	}

	@Test
	void descriptionLosesItsSourceTail() {
		assertThat(EnsemblSearch.description("epidermal growth factor receptor [Source:HGNC Symbol;Acc:HGNC:3236]"))
				.isEqualTo("epidermal growth factor receptor");
		assertThat(EnsemblSearch.description("plain")).isEqualTo("plain");
	}

	@Test
	void menuOffersEverySpecies() {
		assertThat(MenuProbe.itemNames(new EnsemblSearchExtension().getMenu())).containsExactly(
				"plugin:ensembl:genes:human", "plugin:ensembl:genes:mouse", "plugin:ensembl:genes:rat");
		List<Search> started = MenuProbe.click(new EnsemblSearchExtension(), "plugin:ensembl:genes:rat", "Tp53");
		assertThat(((EnsemblSearch) started.get(0)).getSpecies()).isEqualTo(Species.RAT);
	}
}
