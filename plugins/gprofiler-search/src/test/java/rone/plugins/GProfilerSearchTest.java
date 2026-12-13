package rone.plugins;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.util.List;

import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import rone.plugins.GProfilerSearchPlugin.ConvertSearch;
import rone.plugins.GProfilerSearchPlugin.GProfilerSearchExtension;
import rone.plugins.GProfilerSearchPlugin.GostSearch;
import rone.plugins.StubServer.Reply;

class GProfilerSearchTest {

	static final String GOST = "{\"result\":[{\"source\":\"GO:BP\",\"native\":\"GO:0008283\",\"name\":\"cell population proliferation\","
			+ "\"p_value\":0.0001,\"term_size\":1500,\"query_size\":3,\"intersection_size\":2,\"precision\":0.667,\"recall\":0.001,"
			+ "\"intersections\":[[\"IDA\"],[],[\"IEA\",\"TAS\"]]}],"
			+ "\"meta\":{\"genes_metadata\":{\"query\":{\"query_1\":{\"ensgs\":[\"ENSG1\",\"ENSG2\",\"ENSG3\"],"
			+ "\"mapping\":{\"TP53\":[\"ENSG1\"],\"EGFR\":[\"ENSG2\"],\"MYC\":[\"ENSG3\"]}}}}}}";

	static final String CONVERT = "{\"result\":[{\"incoming\":\"TP53\",\"converted\":\"ENSG00000141510\",\"name\":\"TP53\","
			+ "\"description\":\"tumor protein p53\",\"namespaces\":\"HGNC,ENTREZGENE\"},"
			+ "{\"incoming\":\"NOPE\",\"converted\":\"None\",\"name\":\"None\",\"description\":\"None\",\"namespaces\":\"\"}]}";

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
	void gostRowsNameTheSelectedGenesInEachTerm() {
		List<Object[]> rows = GostSearch.parse(GOST);
		assertThat(rows).hasSize(1);
		assertThat(rows.get(0)).containsExactly("GO:BP", "GO:0008283", "cell population proliferation", "0.0001", "1500",
				"3", "2", "0.667", "0.001", "TP53, MYC");
	}

	@Test
	void gostWithoutResultsIsEmpty() {
		assertThat(GostSearch.parse("{\"result\":[],\"meta\":{}}")).isEmpty();
		assertThat(GostSearch.parse("{}")).isEmpty();
	}

	@Test
	void gostWithoutMetadataStillGivesTerms() {
		List<Object[]> rows = GostSearch.parse("{\"result\":[{\"source\":\"KEGG\",\"native\":\"KEGG:04115\","
				+ "\"name\":\"p53 signaling pathway\",\"p_value\":0.01,\"intersections\":[[\"x\"]]}]}");
		assertThat(rows.get(0)[1]).isEqualTo("KEGG:04115");
		assertThat(rows.get(0)[9]).isEqualTo("");
	}

	@Test
	void gostPostsOneListWithTheOrganism() {
		server.handle(r -> Reply.json(GOST));
		GostSearch s = new GostSearch(Species.MOUSE, StubServer.client(), server.url() + "/gprofiler");
		assertThat(s.getSearchResults(new Object[] { "Trp53", null, "Egfr", "Myc" })).hasSize(1);
		assertThat(server.requests()).hasSize(1);
		StubServer.Request r = server.requests().get(0);
		assertThat(r.method).isEqualTo("POST");
		assertThat(r.path).isEqualTo("/gprofiler/api/gost/profile/");
		JSONObject body = new JSONObject(r.body);
		assertThat(body.getString("organism")).isEqualTo("mmusculus");
		assertThat(body.getJSONArray("query").toList()).containsExactly("Trp53", "Egfr", "Myc");
		assertThat(body.getDouble("user_threshold")).isEqualTo(0.05);
		assertThat(body.getBoolean("no_evidences")).isFalse();
	}

	@Test
	void gostReportsGProfilersMessage() {
		server.handle(r -> Reply.status(400, "{\"message\":\"Organism 'xx' not supported\"}"));
		assertThatThrownBy(() -> new GostSearch(Species.HUMAN, StubServer.client(), server.url())
				.getSearchResults(new Object[] { "TP53" })).hasMessageContaining("g:Profiler enrichment failed")
				.hasMessageContaining("Organism 'xx' not supported");
	}

	@Test
	void convertSkipsGenesItCannotConvert() {
		List<Object[]> rows = ConvertSearch.parse(CONVERT);
		assertThat(rows).hasSize(1);
		assertThat(rows.get(0)).containsExactly("TP53", "ENSG00000141510", "TP53", "tumor protein p53", "HGNC,ENTREZGENE");
	}

	@Test
	void convertPostsTargetEnsg() {
		server.handle(r -> Reply.json(CONVERT));
		new ConvertSearch(Species.RAT, StubServer.client(), server.url()).getSearchResults(new Object[] { "Tp53" });
		StubServer.Request r = server.requests().get(0);
		assertThat(r.path).isEqualTo("/api/convert/convert/");
		JSONObject body = new JSONObject(r.body);
		assertThat(body.getString("organism")).isEqualTo("rnorvegicus");
		assertThat(body.getString("target")).isEqualTo("ENSG");
	}

	@Test
	void convertErrorIsReported() {
		server.handle(r -> Reply.status(500, "not json"));
		assertThatThrownBy(() -> new ConvertSearch(Species.HUMAN, StubServer.client(), server.url())
				.getSearchResults(new Object[] { "TP53" })).hasMessageContaining("g:Profiler conversion failed")
				.hasMessageContaining("500");
	}

	@Test
	void wholeSelectionGoesInOneRequest() {
		GostSearch s = new GostSearch(Species.HUMAN, StubServer.client(), server.url());
		assertThat(s.getMaximumSearchSize()).isGreaterThan(10_000);
		assertThat(s.getThreadPoolSize()).isEqualTo(1);
		assertThat(s.getSearchResults(new Object[] { "" })).isEmpty();
		assertThat(server.requests()).isEmpty();
	}

	@Test
	void menuHasBothSearchesForEverySpecies() {
		assertThat(MenuProbe.itemNames(new GProfilerSearchExtension().getMenu())).containsExactly(
				"plugin:gprofiler:gost:human", "plugin:gprofiler:gost:mouse", "plugin:gprofiler:gost:rat",
				"plugin:gprofiler:convert:human", "plugin:gprofiler:convert:mouse", "plugin:gprofiler:convert:rat");
		List<Search> started = MenuProbe.click(new GProfilerSearchExtension(), "plugin:gprofiler:convert:human", "TP53");
		assertThat(started.get(0)).isInstanceOf(ConvertSearch.class);
	}
}
