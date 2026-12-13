package rone.plugins;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.util.List;

import org.json.JSONException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import rone.plugins.NcbiSearchPlugin.EutilsSearch;
import rone.plugins.NcbiSearchPlugin.GeneSearch;
import rone.plugins.NcbiSearchPlugin.GeoSearch;
import rone.plugins.NcbiSearchPlugin.NcbiSearchExtension;
import rone.plugins.StubServer.Reply;

class NcbiSearchTest {

	static final String GENE_IDS = "{\"header\":{},\"esearchresult\":{\"count\":\"1\",\"idlist\":[\"7157\"]}}";
	static final String GENE_SUMMARY = "{\"result\":{\"uids\":[\"7157\"],\"7157\":{\"uid\":\"7157\",\"name\":\"TP53\","
			+ "\"description\":\"tumor protein p53\",\"chromosome\":\"17\",\"maplocation\":\"17p13.1\","
			+ "\"otheraliases\":\"BCC7, LFS1, P53\",\"organism\":{\"scientificname\":\"Homo sapiens\",\"taxid\":9606},"
			+ "\"summary\":\"This gene encodes a tumor suppressor protein.\"}}}";
	static final String GDS_IDS = "{\"esearchresult\":{\"count\":\"2\",\"idlist\":[\"200100\",\"200200\"]}}";
	static final String GDS_SUMMARY = "{\"result\":{\"uids\":[\"200100\",\"200200\"],"
			+ "\"200100\":{\"accession\":\"GSE100\",\"title\":\"p53 targets\",\"gdstype\":\"Expression profiling by array\","
			+ "\"n_samples\":12,\"gpl\":\"570;6244\",\"taxon\":\"Homo sapiens\",\"pdat\":\"2020/01/01\","
			+ "\"pubmedids\":[123,456],\"summary\":\"We studied p53.\"},"
			+ "\"200200\":{\"error\":\"cannot get document summary\"}}}";

	private StubServer server;

	@BeforeEach
	void start() throws IOException {
		server = new StubServer();
	}

	@AfterEach
	void stop() {
		server.close();
	}

	private static Reply route(StubServer.Request r, String search, String summary) {
		return r.path.endsWith("/esearch.fcgi") ? Reply.json(search) : Reply.json(summary);
	}

	@Test
	void geneSearchesThenSummarises() {
		server.handle(r -> route(r, GENE_IDS, GENE_SUMMARY));
		EutilsSearch s = new GeneSearch(Species.HUMAN, StubServer.client(), server.url()).pause(0);
		List<Object[]> rows = s.getSearchResults(new Object[] { "TP53" });
		assertThat(rows).hasSize(1);
		assertThat(rows.get(0)).containsExactly("TP53", "7157", "TP53", "tumor protein p53", "17", "17p13.1",
				"BCC7, LFS1, P53", "Homo sapiens", "This gene encodes a tumor suppressor protein.");
		assertThat(server.requests()).hasSize(2);
		StubServer.Request search = server.requests().get(0);
		assertThat(search.path).isEqualTo("/esearch.fcgi");
		assertThat(search.query).contains("db=gene").contains("term=\"TP53\"[sym] AND human[orgn] AND alive[prop]")
				.contains("retmode=json").contains("tool=RONE").doesNotContain("email");
		assertThat(server.requests().get(1).query).contains("db=gene").contains("id=7157");
	}

	@Test
	void geneNotFoundSkipsTheSummary() {
		server.handle(r -> Reply.json("{\"esearchresult\":{\"count\":\"0\",\"idlist\":[]}}"));
		EutilsSearch s = new GeneSearch(Species.MOUSE, StubServer.client(), server.url()).pause(0);
		assertThat(s.getSearchResults(new Object[] { "Nope1" })).isEmpty();
		assertThat(server.requests()).hasSize(1);
		assertThat(server.requests().get(0).query).contains("mouse[orgn]");
	}

	@Test
	void geoListsSeriesAndSkipsBrokenRecords() {
		server.handle(r -> route(r, GDS_IDS, GDS_SUMMARY));
		EutilsSearch s = new GeoSearch(Species.HUMAN, StubServer.client(), server.url()).pause(0);
		List<Object[]> rows = s.getSearchResults(new Object[] { "TP53" });
		assertThat(rows).hasSize(1);
		assertThat(rows.get(0)).containsExactly("TP53", "GSE100", "p53 targets", "Expression profiling by array", "12",
				"GPL570; GPL6244", "Homo sapiens", "2020/01/01", "123, 456", "We studied p53.");
		assertThat(server.requests().get(0).query).contains("db=gds")
				.contains("\"TP53\"[All Fields] AND \"Homo sapiens\"[Organism] AND gse[Entry Type]")
				.contains("retmax=20");
		assertThat(server.requests().get(1).query).contains("id=200100,200200");
	}

	@Test
	void eutilsErrorsBecomeFailures() {
		assertThatThrownBy(() -> EutilsSearch.ids("{\"error\":\"API rate limit exceeded\"}"))
				.isInstanceOf(JSONException.class).hasMessageContaining("rate limit");
		assertThatThrownBy(() -> EutilsSearch.ids("{\"esearchresult\":{\"ERROR\":\"Invalid query\"}}"))
				.hasMessageContaining("Invalid query");
		server.handle(r -> Reply.json("{\"error\":\"API rate limit exceeded\"}"));
		assertThatThrownBy(() -> new GeneSearch(Species.RAT, StubServer.client(), server.url()).pause(0)
				.getSearchResults(new Object[] { "Tp53" })).hasMessageContaining("NCBI Gene search for Tp53 failed");
	}

	@Test
	void pausesBetweenRequests() {
		server.handle(r -> Reply.json("{\"esearchresult\":{\"idlist\":[]}}"));
		EutilsSearch s = new GeneSearch(Species.HUMAN, StubServer.client(), server.url()).pause(150);
		long start = System.nanoTime();
		s.getSearchResults(new Object[] { "A", "B" });
		assertThat((System.nanoTime() - start) / 1_000_000).isGreaterThanOrEqualTo(300);
		assertThat(new GeneSearch(Species.HUMAN).mPauseMillis).isGreaterThanOrEqualTo(334);
	}

	@Test
	void symbolsAreQuoted() {
		assertThat(EutilsSearch.symbol("HLA-A")).isEqualTo("\"HLA-A\"");
		assertThat(EutilsSearch.symbol("A\"B")).isEqualTo("\"AB\"");
	}

	@Test
	void oneGeneAtATimeOnOneThread() {
		EutilsSearch s = new GeoSearch(Species.HUMAN);
		assertThat(s.getMaximumSearchSize()).isEqualTo(1);
		assertThat(s.getThreadPoolSize()).isEqualTo(1);
	}

	@Test
	void menuHasBothSearchesForEverySpecies() {
		assertThat(MenuProbe.itemNames(new NcbiSearchExtension().getMenu())).containsExactly("plugin:ncbi:gene:human",
				"plugin:ncbi:gene:mouse", "plugin:ncbi:gene:rat", "plugin:ncbi:geo:human", "plugin:ncbi:geo:mouse",
				"plugin:ncbi:geo:rat");
		List<Search> started = MenuProbe.click(new NcbiSearchExtension(), "plugin:ncbi:geo:mouse", "Trp53");
		assertThat(started.get(0)).isInstanceOf(GeoSearch.class);
		assertThat(((GeoSearch) started.get(0)).getSpecies()).isEqualTo(Species.MOUSE);
	}
}
