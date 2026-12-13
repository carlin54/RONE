package rone.plugins;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import rone.plugins.InterMineSearchPlugin.InterMineSearch;
import rone.plugins.InterMineSearchPlugin.InterMineSearchExtension;
import rone.plugins.InterMineSearchPlugin.Mine;
import rone.plugins.InterMineSearchPlugin.Query;
import rone.plugins.StubServer.Reply;

class InterMineSearchTest {

	static final String PATHWAYS = "{\"results\":[[\"7157\",\"TP53\",\"tumor protein p53\",\"Homo sapiens\",\"R-HSA-69541\",\"Stabilization of p53\"],"
			+ "[\"7157\",\"TP53\",\"tumor protein p53\",\"Homo sapiens\",\"hsa04115\",null]],\"wasSuccessful\":true,\"error\":null,\"statusCode\":200}";

	static final Mine HUMAN = InterMineSearchPlugin.MINES.get(0);

	private StubServer server;

	@BeforeEach
	void start() throws IOException {
		server = new StubServer();
	}

	@AfterEach
	void stop() {
		server.close();
	}

	private InterMineSearch search(Query q) {
		return new InterMineSearch(HUMAN, q, StubServer.client(), server.url() + "/humanmine/service/");
	}

	@Test
	void parsesRowsAndBlanksNulls() {
		List<Object[]> rows = InterMineSearch.parse(6, PATHWAYS);
		assertThat(rows).hasSize(2);
		assertThat(rows.get(0)).containsExactly("7157", "TP53", "tumor protein p53", "Homo sapiens", "R-HSA-69541",
				"Stabilization of p53");
		assertThat(rows.get(1)[5]).isEqualTo("");
	}

	@Test
	void shortRowsArePaddedAndErrorsRaised() {
		assertThat(InterMineSearch.parse(3, "{\"results\":[[\"1\"]]}").get(0)).containsExactly("1", "", "");
		assertThatThrownBy(() -> InterMineSearch.parse(3, "{\"wasSuccessful\":false,\"error\":\"bad path\",\"results\":[]}"))
				.hasMessageContaining("bad path");
	}

	@Test
	void queryLooksUpTheGeneInTheMinesOrganism() {
		String xml = InterMineSearch.queryXml(Query.GO, "Tp53", "Rattus norvegicus");
		assertThat(xml).contains("view=\"Gene.primaryIdentifier Gene.symbol Gene.organism.name "
				+ "Gene.goAnnotation.ontologyTerm.identifier").contains("op=\"LOOKUP\" value=\"Tp53\"")
				.contains("<constraint path=\"Gene.organism.name\" op=\"=\" value=\"Rattus norvegicus\"/>");
		assertThat(InterMineSearch.queryXml(Query.PATHWAYS, "A&\"B", null)).contains("value=\"A&amp;&quot;B\"")
				.doesNotContain("Gene.organism.name\" op");
	}

	@Test
	void sendsOneQueryPerGeneToTheServiceRoot() {
		server.handle(r -> Reply.json(PATHWAYS));
		List<Object[]> rows = search(Query.PATHWAYS).getSearchResults(new Object[] { "TP53", null, " ", "EGFR" });
		assertThat(rows).hasSize(4);
		assertThat(server.requests()).hasSize(2);
		StubServer.Request r = server.requests().get(0);
		assertThat(r.path).isEqualTo("/humanmine/service/query/results");
		assertThat(r.query).contains("format=json").contains("Gene.pathways.identifier").contains("value=\"TP53\"")
				.doesNotContain("op=\"=\"");
	}

	@Test
	void failuresNameTheMineAndGene() {
		server.handle(r -> Reply.status(500, "boom"));
		assertThatThrownBy(() -> search(Query.GO).getSearchResults(new Object[] { "TP53" }))
				.hasMessageContaining("HumanMine search for TP53 failed").hasMessageContaining("500");
	}

	@Test
	void allianceMineEntriesKeepOneOrganism() {
		Mine rat = InterMineSearchPlugin.MINES.stream().filter(m -> m.id.equals("alliancemine-rat")).findFirst().get();
		server.handle(r -> Reply.json("{\"results\":[]}"));
		InterMineSearch s = new InterMineSearch(rat, Query.PATHWAYS, StubServer.client(), server.url());
		assertThat(s.getTitle()).isEqualTo("AllianceMine rat Pathways");
		s.getSearchResults(new Object[] { "Tp53" });
		assertThat(server.requests().get(0).query).contains("value=\"Rattus norvegicus\"");
		assertThat(rat.toString()).isEqualTo("AllianceMine (rat)");
	}

	@Test
	void titleAndColumnsFollowTheQuery() {
		InterMineSearch s = search(Query.GO);
		assertThat(s.getTitle()).isEqualTo("HumanMine GO Annotations");
		assertThat(s.getColumnIdentifers()).containsExactly("Gene Primary Identifier", "Gene Symbol", "Organism", "GO Term",
				"GO Term Name", "Namespace", "Evidence Code");
		assertThat(s.getMaximumSearchSize()).isEqualTo(1);
	}

	@Test
	void minesHaveUniqueIdsAndHttpsRoots() {
		assertThat(InterMineSearchPlugin.MINES).extracting(m -> m.id).doesNotHaveDuplicates();
		assertThat(InterMineSearchPlugin.MINES).allSatisfy(m -> assertThat(m.serviceRoot).startsWith("https://")
				.endsWith("/service"));
	}

	@Test
	void serviceRootCanBeOverridden() {
		System.setProperty("rone.intermine.humanmine.url", "http://localhost:1/hm/service/");
		try {
			assertThat(HUMAN.root()).isEqualTo("http://localhost:1/hm/service");
		} finally {
			System.clearProperty("rone.intermine.humanmine.url");
		}
		assertThat(HUMAN.root()).isEqualTo(HUMAN.serviceRoot);
	}

	@Test
	void menuHasBothQueriesForEveryMine() {
		List<String> names = MenuProbe.itemNames(new InterMineSearchExtension().getMenu());
		assertThat(names).hasSize(InterMineSearchPlugin.MINES.size() * 2);
		assertThat(names).contains("plugin:intermine:humanmine:pathways", "plugin:intermine:humanmine:go");
		List<Search> started = MenuProbe.click(new InterMineSearchExtension(), "plugin:intermine:humanmine:go", "TP53");
		assertThat(((InterMineSearch) started.get(0)).getMine()).isSameAs(HUMAN);
		assertThat(((InterMineSearch) started.get(0)).getQuery()).isEqualTo(Query.GO);
	}
}
