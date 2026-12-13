package rone.plugins;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.json.JSONException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.HttpServer;

import rone.plugins.TargetMineSearchPlugin.TargetMineSearch;

class TargetMineSearchTest {

	private HttpServer server;
	private String root;
	private final List<String> queries = new CopyOnWriteArrayList<>();
	private final AtomicReference<String> body = new AtomicReference<>();
	private final AtomicInteger status = new AtomicInteger(200);

	static String fixture(String name) throws IOException {
		try (InputStream in = TargetMineSearchTest.class.getResourceAsStream("/targetmine/" + name)) {
			return new String(in.readAllBytes(), StandardCharsets.UTF_8);
		}
	}

	@BeforeEach
	void start() throws IOException {
		body.set(fixture("TP53.json"));
		server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
		server.createContext("/targetmine/service/query/results", ex -> {
			String raw = ex.getRequestURI().getRawQuery();
			queries.add(URLDecoder.decode(raw, StandardCharsets.UTF_8));
			byte[] bytes = body.get().getBytes(StandardCharsets.UTF_8);
			ex.getResponseHeaders().add("Content-Type", "application/json");
			ex.sendResponseHeaders(status.get(), bytes.length);
			try (OutputStream out = ex.getResponseBody()) {
				out.write(bytes);
			}
		});
		server.start();
		root = "http://127.0.0.1:" + server.getAddress().getPort() + "/targetmine/service";
	}

	@AfterEach
	void stop() {
		server.stop(0);
	}

	private TargetMineSearch search() {
		return new TargetMineSearch(new WebClient().retryPause(0).maxAttempts(1), root + "/");
	}

	@Test
	void parsesRowsAndBlanksNulls() throws IOException {
		List<Object[]> rows = TargetMineSearch.parse(fixture("TP53.json"));
		assertThat(rows).hasSize(2);
		assertThat(rows.get(0)).containsExactly("7157", "TP53", "tumor protein p53", "hsa04115",
				"p53 signaling pathway - Homo sapiens (human)", "Homo sapiens", "Cellular Processes", "Cell growth and death");
		assertThat(rows.get(1)[6]).isEqualTo("");
		assertThat(rows.get(1)[7]).isEqualTo("");
	}

	@Test
	void shortRowsArePadded() {
		List<Object[]> rows = TargetMineSearch.parse("{\"results\":[[\"1\",\"A\"]],\"wasSuccessful\":true,\"error\":null}");
		assertThat(rows.get(0)).hasSize(8).startsWith("1", "A").endsWith("", "");
	}

	@Test
	void noResults() {
		assertThat(TargetMineSearch.parse("{\"results\":[],\"wasSuccessful\":true,\"error\":null}")).isEmpty();
		assertThat(TargetMineSearch.parse("{\"wasSuccessful\":true}")).isEmpty();
	}

	@Test
	void intermineErrorsAreRaised() {
		assertThatThrownBy(() -> TargetMineSearch.parse("{\"wasSuccessful\":false,\"error\":\"Unknown path Gene.foo\",\"statusCode\":400}"))
				.isInstanceOf(JSONException.class).hasMessageContaining("Unknown path");
	}

	@Test
	void queryXmlUsesLookupAndTheOldColumns() {
		String xml = TargetMineSearch.queryXml("TP53");
		assertThat(xml).contains("op=\"LOOKUP\"").contains("value=\"TP53\"").contains("model=\"genomic\"")
				.contains("view=\"Gene.primaryIdentifier Gene.symbol Gene.name Gene.pathways.identifier");
		assertThat(TargetMineSearch.VIEW).hasSameSizeAs(TargetMineSearch.COLUMNS);
	}

	@Test
	void queryXmlEscapesTheGene() {
		assertThat(TargetMineSearch.queryXml("a\"<b>&c")).contains("value=\"a&quot;&lt;b&gt;&amp;c\"");
	}

	@Test
	void sendsTheQueryToTheService() {
		ArrayList<Object[]> rows = search().getSearchResults(new Object[] { "TP53" });
		assertThat(rows).hasSize(2);
		assertThat(queries).hasSize(1);
		assertThat(queries.get(0)).contains("format=json").contains("value=\"TP53\"");
	}

	@Test
	void oneRequestPerGeneAndBlanksSkipped() {
		search().getSearchResults(new Object[] { "TP53", " ", null, "EGFR" });
		assertThat(queries).hasSize(2);
	}

	@Test
	void httpErrorsNameTheGene() {
		status.set(500);
		body.set("Internal error");
		assertThatThrownBy(() -> search().getSearchResults(new Object[] { "TP53" }))
				.isInstanceOf(IllegalStateException.class).hasMessageContaining("TP53").hasMessageContaining("HTTP 500");
	}

	@Test
	void htmlInsteadOfJsonIsAnError() {
		body.set("<html>maintenance</html>");
		assertThatThrownBy(() -> search().getSearchResults(new Object[] { "TP53" })).isInstanceOf(IllegalStateException.class);
	}

	@Test
	void menu() {
		javax.swing.JMenu menu = new TargetMineSearchPlugin.TargetMineSearchExtension().getMenu();
		assertThat(menu.getText()).isEqualTo("TargetMine");
		assertThat(menu.getItemCount()).isEqualTo(2);
		assertThat(menu.getItem(0).getName()).isEqualTo("plugin:targetmine:human");
		assertThat(menu.getItem(0).getText()).isEqualTo("with Human Gene Symbols");
		assertThat(menu.getItem(1).getName()).isEqualTo("plugin:targetmine:genes");
		assertThat(menu.getItem(1).getText()).isEqualTo("with Gene Symbols (all organisms)");
	}

	@Test
	void allOrganismsByDefault() {
		assertThat(new TargetMineSearch().getOrganism()).isNull();
		assertThat(TargetMineSearch.queryXml("TP53")).doesNotContain("extraValue");
		assertThat(new TargetMineSearch().organism("  ").getOrganism()).isNull();
	}

	@Test
	void humanOnlySendsTheShortOrganismName() {
		assertThat(TargetMineSearch.queryXml("TP53", TargetMineSearch.HUMAN))
				.contains("<constraint path=\"Gene\" op=\"LOOKUP\" value=\"TP53\" extraValue=\"H. sapiens\"/>");
		search().organism(TargetMineSearch.HUMAN).getSearchResults(new Object[] { "TP53" });
		assertThat(queries).singleElement().asString().contains("extraValue=\"H. sapiens\"");
	}

	@Test
	void organismIsEscaped() {
		assertThat(TargetMineSearch.queryXml("X", "a\"b")).contains("extraValue=\"a&quot;b\"");
	}

	@Test
	void settings() {
		TargetMineSearch s = new TargetMineSearch();
		assertThat(s.getTitle()).isEqualTo("TargetMine");
		assertThat(s.getColumnIdentifers()).containsExactly(TargetMineSearch.COLUMNS);
	}
}
