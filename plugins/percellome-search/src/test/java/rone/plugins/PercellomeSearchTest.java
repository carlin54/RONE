package rone.plugins;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.sun.net.httpserver.HttpServer;

import rone.plugins.PercellomeSearchPlugin.PercellomeSearch;
import rone.plugins.PercellomeSearchPlugin.PercellomeSearch.SearchMode;
import rone.plugins.PercellomeSearchPlugin.PercellomeSearch.Species;

/**
 * Percellome has been offline since 2025, so these responses are not recordings: they
 * follow the shapes RONE 1.x parsed and the PercellomeWeb API manual.
 */
class PercellomeSearchTest {

	private static final String DESCRIPTION = "cytochrome P450 1A1\n<<<BiologicalProcess>>>\nxenobiotic metabolic process\n"
			+ "<<<CellularComponent>>>\nendoplasmic reticulum membrane\n<<<MolecularFunction>>>\nheme binding\n";

	private HttpServer server;
	private String base;
	private final Map<String, String> bodies = new ConcurrentHashMap<>();
	private final List<String> paths = new CopyOnWriteArrayList<>();

	@BeforeEach
	void start() throws IOException {
		server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
		server.createContext("/PDBR/v1.dll/ds/rest/tools/", ex -> {
			String path = ex.getRequestURI().getPath();
			paths.add(path);
			String body = bodies.get(path);
			int status = body == null ? 404 : 200;
			byte[] bytes = (body == null ? "" : body).getBytes(StandardCharsets.UTF_8);
			ex.sendResponseHeaders(status, bytes.length == 0 ? -1 : bytes.length);
			if (bytes.length > 0) {
				try (OutputStream out = ex.getResponseBody()) {
					out.write(bytes);
				}
			}
			ex.close();
		});
		server.start();
		base = "http://127.0.0.1:" + server.getAddress().getPort() + "/PDBR/v1.dll/ds/rest/tools";
	}

	@AfterEach
	void stop() {
		server.stop(0);
	}

	private PercellomeSearch search(SearchMode mode, Species species) {
		return new PercellomeSearch(mode, species, new WebClient().retryPause(0).maxAttempts(1), base);
	}

	@Test
	void geneSearchReturnsEveryMatchingProbe() {
		bodies.put("/PDBR/v1.dll/ds/rest/tools/psid/mouse/Cyp1a",
				"[{\"id\":\"1422217_a_at\",\"Common\":\"Cyp1a1\"},{\"id\":\"1422218_at\",\"Common\":\"Cyp1a2\"}]");
		List<Object[]> rows = search(SearchMode.WITH_GENE_SYMBOLS, Species.Mouse).getSearchResults(new Object[] { "Cyp1a" });
		assertThat(rows).hasSize(2);
		assertThat(rows.get(0)).containsExactly("Cyp1a", "1422217_a_at", "Cyp1a1");
		assertThat(rows.get(1)).containsExactly("Cyp1a", "1422218_at", "Cyp1a2");
	}

	/** Regression: probe lookups always used mouse, whatever species was chosen. */
	@Test
	void probeSearchUsesTheChosenSpecies() {
		bodies.put("/PDBR/v1.dll/ds/rest/tools/geneinfo/rat/1370269_at",
				"[{\"Common\":\"Cyp1a1\",\"Descruption\":" + JSONObject.quote(DESCRIPTION) + "}]");
		List<Object[]> rows = search(SearchMode.WITH_PROBE_IDS, Species.Rat).getSearchResults(new Object[] { "1370269_at" });
		assertThat(paths).containsExactly("/PDBR/v1.dll/ds/rest/tools/geneinfo/rat/1370269_at");
		assertThat(rows).hasSize(1);
		assertThat(rows.get(0)).containsExactly("1370269_at", "Cyp1a1", "xenobiotic metabolic process",
				"endoplasmic reticulum membrane", "heme binding");
	}

	@Test
	void nothingFoundShapes() {
		bodies.put("/PDBR/v1.dll/ds/rest/tools/psid/mouse/NOPE", "[null]");
		assertThat(search(SearchMode.WITH_GENE_SYMBOLS, Species.Mouse).getSearchResults(new Object[] { "NOPE" })).isEmpty();
		assertThat(search(SearchMode.WITH_GENE_SYMBOLS, Species.Mouse).getSearchResults(new Object[] { "MISSING404" })).isEmpty();
	}

	@ParameterizedTest
	@ValueSource(strings = {
			"[{\"id\":\"p1\",\"Common\":\"G\"}]",
			"[[{\"id\":\"p1\",\"Common\":\"G\"}]]",
			"{\"id\":\"p1\",\"Common\":\"G\"}",
			"[\"{\\\"id\\\":\\\"p1\\\",\\\"Common\\\":\\\"G\\\"}\"]",
			"  [ {\"id\":\"p1\",\"Common\":\"G\"} , null ]  " })
	void acceptsEveryResponseShape(String body) {
		List<JSONObject> records = PercellomeSearch.records(body);
		assertThat(records).hasSize(1);
		assertThat(records.get(0).getString("id")).isEqualTo("p1");
	}

	@Test
	void emptyBodies() {
		assertThat(PercellomeSearch.records("")).isEmpty();
		assertThat(PercellomeSearch.records(null)).isEmpty();
		assertThat(PercellomeSearch.records("[]")).isEmpty();
		assertThat(PercellomeSearch.records("[null]")).isEmpty();
	}

	/** Regression: bad JSON made the old loop retry the same gene forever. */
	@Test
	void badJsonFailsOnceInsteadOfLoopingForever() {
		bodies.put("/PDBR/v1.dll/ds/rest/tools/psid/mouse/Bad", "<html>error</html>");
		assertThatThrownBy(() -> search(SearchMode.WITH_GENE_SYMBOLS, Species.Mouse).getSearchResults(new Object[] { "Bad" }))
				.isInstanceOf(IllegalStateException.class).hasMessageContaining("Bad");
		assertThat(paths).hasSize(1);
	}

	@Test
	void unreachableHostExplainsThatPercellomeIsOffline() {
		PercellomeSearch s = new PercellomeSearch(SearchMode.WITH_GENE_SYMBOLS, Species.Mouse,
				new WebClient().retryPause(0).maxAttempts(1), "http://percellome.invalid/PDBR");
		assertThatThrownBy(() -> s.getSearchResults(new Object[] { "Cyp1a1" }))
				.isInstanceOf(IllegalStateException.class).hasMessageContaining("offline");
	}

	/** Regression: the old parser cut sections at offsets computed before removing line breaks. */
	@Test
	void descriptionSectionsAreSplitCorrectly() {
		assertThat(PercellomeSearch.parseDescription(DESCRIPTION))
				.containsExactly("xenobiotic metabolic process", "endoplasmic reticulum membrane", "heme binding");
	}

	@Test
	void descriptionWithMissingOrReorderedSections() {
		assertThat(PercellomeSearch.parseDescription("<<<MolecularFunction>>>a\nb<<<BiologicalProcess>>>c"))
				.containsExactly("c", "", "a b");
		assertThat(PercellomeSearch.parseDescription(null)).containsExactly("", "", "");
		assertThat(PercellomeSearch.parseDescription("plain text")).containsExactly("", "", "");
	}

	@Test
	void descriptionFieldSpelledCorrectlyIsAlsoRead() {
		bodies.put("/PDBR/v1.dll/ds/rest/tools/geneinfo/mouse/p", "[{\"Common\":\"G\",\"Description\":\"<<<MolecularFunction>>>x\"}]");
		assertThat(search(SearchMode.WITH_PROBE_IDS, Species.Mouse).getSearchResults(new Object[] { "p" }).get(0)[4]).isEqualTo("x");
	}

	@Test
	void urlsEncodeAndUseSpeciesPath() {
		PercellomeSearch s = search(SearchMode.WITH_GENE_SYMBOLS, Species.Human);
		assertThat(s.psidUrl("CYP 1")).endsWith("/psid/human/CYP%201");
		assertThat(s.geneInfoUrl("x/y")).endsWith("/geneinfo/human/x%2Fy");
	}

	@Test
	void columnsDependOnMode() {
		assertThat(search(SearchMode.WITH_PROBE_IDS, Species.Mouse).getColumnIdentifers()).hasSize(5).startsWith("Probe (Affy ID)");
		assertThat(search(SearchMode.WITH_GENE_SYMBOLS, Species.Mouse).getColumnIdentifers()).hasSize(3).startsWith("Gene Symbol");
	}

	@Test
	void menuHasBothSearches() {
		javax.swing.JMenu menu = new PercellomeSearchPlugin.PercellomeSearchExtension().getMenu();
		assertThat(menu.getText()).isEqualTo("Percellome");
		assertThat(menu.getItemCount()).isEqualTo(2);
	}
}
