package rone.plugins;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

import javax.swing.JMenu;

import org.json.JSONException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.HttpServer;

import rone.plugins.ReactomeSearchPlugin.ReactomeSearch;

class ReactomeSearchTest {

	private HttpServer server;
	private String base;
	private final List<String> requests = new CopyOnWriteArrayList<>();
	private final Map<String, Integer> statusFor = new ConcurrentHashMap<>();

	static String fixture(String name) throws IOException {
		try (InputStream in = ReactomeSearchTest.class.getResourceAsStream("/reactome/" + name)) {
			return new String(in.readAllBytes(), StandardCharsets.UTF_8);
		}
	}

	@BeforeEach
	void start() throws IOException {
		server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
		server.createContext("/AnalysisService/identifier/", ex -> {
			String uri = ex.getRequestURI().toString();
			requests.add(uri);
			String gene = ex.getRequestURI().getPath().replaceAll(".*/", "");
			String page = uri.replaceAll(".*[?&]page=(\\d+).*", "$1");
			int status = statusFor.getOrDefault(gene, 200);
			String body;
			if (status != 200) {
				body = "{\"code\":" + status + ",\"reason\":\"Not Found\",\"messages\":[\"No identifiers were found\"]}";
			} else {
				body = fixture(gene + "-page" + page + ".json");
			}
			byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
			ex.getResponseHeaders().add("Content-Type", "application/json");
			ex.sendResponseHeaders(status, bytes.length);
			try (OutputStream out = ex.getResponseBody()) {
				out.write(bytes);
			}
		});
		server.start();
		base = "http://127.0.0.1:" + server.getAddress().getPort() + "/AnalysisService";
	}

	@AfterEach
	void stop() {
		server.stop(0);
	}

	private ReactomeSearch search() {
		return new ReactomeSearch(new WebClient().retryPause(0).maxAttempts(1), base + "/");
	}

	@Test
	void parsesPathwayRows() throws IOException {
		ReactomeSearch.Page page = ReactomeSearch.parse("EGFR", fixture("EGFR-page1.json"));
		assertThat(page.pathwaysFound).isEqualTo(3);
		assertThat(page.rows).hasSize(2);
		assertThat(page.rows.get(0)).containsExactly("EGFR", "Homo sapiens", "Signaling by EGFR", "R-HSA-177929",
				"false", "false", "0.0035", "0.0071", "0.21");
		assertThat(page.rows.get(1)[4]).isEqualTo("true");
	}

	@Test
	void missingAndNullFieldsBecomeEmpty() throws IOException {
		ReactomeSearch.Page page = ReactomeSearch.parse("EGFR", fixture("EGFR-page2.json"));
		assertThat(page.rows.get(0)[8]).isEqualTo("");
		assertThat(ReactomeSearch.parse("X", "{\"pathways\":[{}]}").rows.get(0)).containsExactly("X", "", "", "", "", "", "", "", "");
	}

	@Test
	void noPathwaysKey() {
		ReactomeSearch.Page page = ReactomeSearch.parse("X", "{\"summary\":{}}");
		assertThat(page.rows).isEmpty();
		assertThat(page.pathwaysFound).isZero();
	}

	@Test
	void invalidJsonIsAnError() {
		assertThatThrownBy(() -> ReactomeSearch.parse("X", "<html>Service down</html>")).isInstanceOf(JSONException.class);
	}

	@Test
	void everyColumnIsFilled() throws IOException {
		for (Object[] row : ReactomeSearch.parse("EGFR", fixture("EGFR-page1.json")).rows) {
			assertThat(row).hasSize(ReactomeSearch.COLUMNS.length).doesNotContainNull();
		}
	}

	@Test
	void urlEncodesTheGeneAndAsksForAPage() {
		String url = ReactomeSearch.url("https://reactome.org/AnalysisService", "HLA-A*02", 500, 3);
		assertThat(url).startsWith("https://reactome.org/AnalysisService/identifier/HLA-A*02?")
				.contains("pageSize=500").contains("page=3").contains("includeDisease=true").contains("interactors=false");
		assertThat(ReactomeSearch.url("http://x", "A B", 1, 1)).contains("/identifier/A%20B?");
	}

	@Test
	void followsPagesUntilAllPathwaysAreRead() throws IOException {
		// Page size 2 with pathwaysFound = 3, so a second page is needed and no third.
		List<Object[]> rows = new ArrayList<>(search().pageSize(2).search("EGFR"));
		assertThat(requests).hasSize(2);
		assertThat(requests.get(1)).contains("page=2");
		assertThat(rows).extracting(r -> r[3]).containsExactly("R-HSA-177929", "R-HSA-1236382", "R-HSA-5638302");
	}

	@Test
	void unknownGeneGivesNoRowsInsteadOfFailing() {
		statusFor.put("NOTAGENE", 404);
		assertThat(search().getSearchResults(new Object[] { "NOTAGENE" })).isEmpty();
	}

	@Test
	void serverErrorIsReportedWithTheGene() {
		statusFor.put("TP53", 500);
		assertThatThrownBy(() -> search().getSearchResults(new Object[] { "TP53" }))
				.isInstanceOf(IllegalStateException.class).hasMessageContaining("TP53").hasMessageContaining("HTTP 500");
	}

	@Test
	void blankRequestsAreSkipped() {
		assertThat(search().getSearchResults(new Object[] { null, " ", "" })).isEmpty();
		assertThat(requests).isEmpty();
	}

	@Test
	void searchSettings() {
		ReactomeSearch s = new ReactomeSearch();
		assertThat(s.getTitle()).isEqualTo("Reactome");
		assertThat(s.getColumnIdentifers()).hasSize(9).startsWith("Gene Symbol");
		assertThat(s.getMaximumSearchSize()).isEqualTo(1);
	}

	@Test
	void menuHasTheGeneSearch() {
		JMenu menu = new ReactomeSearchPlugin.ReactomeSearchExtension().getMenu();
		assertThat(menu.getText()).isEqualTo("Reactome");
		assertThat(menu.getItem(0).getText()).isEqualTo("with Gene Symbols");
	}

	@Test
	void menuStartsASearchWithTheSelection() {
		ReactomeSearchPlugin.ReactomeSearchExtension extension = new ReactomeSearchPlugin.ReactomeSearchExtension();
		List<Search> started = new ArrayList<>();
		extension.setSearchCallback(new SearchCallback() {
			@Override
			public void startSearch(Search search) {
				started.add(search);
			}

			@Override
			public Selection getSelection() {
				return new Selection(new String[] { "Gene" }, List.<Object[]>of(new Object[] { "TP53" }, new Object[] { "TP53" }, new Object[] { "EGFR" }));
			}
		});
		extension.getMenu().getItem(0).doClick();
		assertThat(started).hasSize(1);
		assertThat(started.get(0).getSelectionRequests()).containsExactlyInAnyOrder("TP53", "EGFR");
	}

	@Test
	void emptySelectionStartsNothing() {
		ReactomeSearchPlugin.ReactomeSearchExtension extension = new ReactomeSearchPlugin.ReactomeSearchExtension();
		List<Search> started = new ArrayList<>();
		extension.setSearchCallback(new SearchCallback() {
			@Override
			public void startSearch(Search search) {
				started.add(search);
			}

			@Override
			public Selection getSelection() {
				return new Selection(new String[0], List.of());
			}
		});
		extension.getMenu().getItem(0).doClick();
		assertThat(started).isEmpty();
	}
}
