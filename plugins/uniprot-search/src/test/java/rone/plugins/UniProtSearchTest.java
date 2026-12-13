package rone.plugins;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import rone.plugins.StubServer.Reply;
import rone.plugins.UniProtSearchPlugin.UniProtSearch;
import rone.plugins.UniProtSearchPlugin.UniProtSearchExtension;

class UniProtSearchTest {

	static final String TSV = "Entry\tEntry Name\tGene Names (primary)\tProtein names\tOrganism\tLength\tFunction [CC]\t"
			+ "Subcellular location [CC]\tInvolvement in disease\n"
			+ "P04637\tP53_HUMAN\tTP53\tCellular tumor antigen p53\tHomo sapiens (Human)\t393\t"
			+ "FUNCTION: Multifunctional transcription factor {ECO:0000269|PubMed:11025664}.\t"
			+ "SUBCELLULAR LOCATION: Cytoplasm {ECO:0000269}. Nucleus\tDISEASE: Li-Fraumeni syndrome\n";

	private StubServer server;

	@BeforeEach
	void start() throws IOException {
		server = new StubServer();
	}

	@AfterEach
	void stop() {
		server.close();
	}

	private UniProtSearch search(Species species) {
		return new UniProtSearch(species, StubServer.client(), server.url() + "/");
	}

	@Test
	void parsesTsvByHeaderAndCleansComments() {
		List<Object[]> rows = UniProtSearch.parse("TP53", TSV);
		assertThat(rows).hasSize(1);
		assertThat(rows.get(0)).containsExactly("TP53", "P04637", "P53_HUMAN", "TP53", "Cellular tumor antigen p53",
				"Homo sapiens (Human)", "393", "Multifunctional transcription factor.", "Cytoplasm. Nucleus",
				"Li-Fraumeni syndrome", "Swiss-Prot (reviewed)");
	}

	@Test
	void fallsBackToUnreviewedEntries() {
		server.handle(r -> r.query.contains("reviewed:true") ? Reply.text("Entry\tEntry Name\n")
				: Reply.text("Entry\tEntry Name\nQ9QX70\tQ9QX70_RAT\n"));
		List<Object[]> rows = search(Species.RAT).getSearchResults(new Object[] { "Egfr" });
		assertThat(rows).hasSize(1);
		assertThat(rows.get(0)[1]).isEqualTo("Q9QX70");
		assertThat(rows.get(0)[10]).isEqualTo("TrEMBL (unreviewed)");
		assertThat(server.requests()).hasSize(2);
		assertThat(server.requests().get(1).query).contains("(gene_exact:Egfr) AND (organism_id:10116)&")
				.doesNotContain("reviewed");
	}

	@Test
	void noEntriesAtAllMeansNoRows() {
		server.handle(r -> Reply.text("Entry\tEntry Name\n"));
		assertThat(search(Species.HUMAN).getSearchResults(new Object[] { "NOTAGENE123" })).isEmpty();
		assertThat(server.requests()).hasSize(2);
	}

	@Test
	void reorderedColumnsStillLandInTheRightPlace() {
		String tsv = "Length\tEntry\n393\tP04637\n";
		Object[] row = UniProtSearch.parse("TP53", tsv).get(0);
		assertThat(row[1]).isEqualTo("P04637");
		assertThat(row[6]).isEqualTo("393");
		assertThat(row[2]).isEqualTo("");
	}

	@Test
	void headerOnlyMeansNoResults() {
		assertThat(UniProtSearch.parse("NOPE", "Entry\tEntry Name\n")).isEmpty();
		assertThat(UniProtSearch.parse("NOPE", "")).isEmpty();
	}

	@Test
	void answerWithoutEntryColumnIsAnError() {
		assertThatThrownBy(() -> UniProtSearch.parse("TP53", "<html>oops</html>\n"))
				.isInstanceOf(IllegalStateException.class).hasMessageContaining("Entry");
	}

	@Test
	void queryAsksForReviewedEntriesOfTheSpecies() {
		assertThat(UniProtSearch.query("TP53", Species.HUMAN))
				.isEqualTo("(gene_exact:TP53) AND (organism_id:9606) AND (reviewed:true)");
		assertThat(UniProtSearch.query("Trp53", Species.MOUSE)).contains("organism_id:10090");
		assertThat(UniProtSearch.query("HLA A", Species.HUMAN)).contains("gene_exact:\"HLA A\"");
	}

	@Test
	void sendsOneRequestPerGeneWithTsvFields() {
		server.handle(r -> Reply.text(TSV));
		List<Object[]> rows = search(Species.HUMAN).getSearchResults(new Object[] { "TP53", " ", null, "EGFR" });
		assertThat(rows).hasSize(2);
		assertThat(rows.get(1)[0]).isEqualTo("EGFR");
		assertThat(server.requests()).hasSize(2);
		StubServer.Request r = server.requests().get(0);
		assertThat(r.method).isEqualTo("GET");
		assertThat(r.path).isEqualTo("/uniprotkb/search");
		assertThat(r.query).contains("query=(gene_exact:TP53) AND (organism_id:9606) AND (reviewed:true)")
				.contains("format=tsv").contains("fields=accession,id,gene_primary,protein_name");
	}

	@Test
	void serverErrorNamesTheGene() {
		server.handle(r -> Reply.status(400, "{\"messages\":[\"bad query\"]}"));
		assertThatThrownBy(() -> search(Species.RAT).getSearchResults(new Object[] { "Tp53" }))
				.hasMessageContaining("UniProt search for Tp53 failed").hasMessageContaining("400");
	}

	@Test
	void searchesOneGeneAtATime() {
		UniProtSearch s = search(Species.HUMAN);
		assertThat(s.getMaximumSearchSize()).isEqualTo(1);
		assertThat(s.getColumnIdentifers()).hasSize(UniProtSearch.COLUMNS.length).startsWith("Gene Symbol");
	}

	@Test
	void menuOffersEverySpecies() {
		assertThat(MenuProbe.itemNames(new UniProtSearchExtension().getMenu())).containsExactly(
				"plugin:uniprot:proteins:human", "plugin:uniprot:proteins:mouse", "plugin:uniprot:proteins:rat");
		List<Search> started = MenuProbe.click(new UniProtSearchExtension(), "plugin:uniprot:proteins:mouse", "Trp53",
				"Trp53", "Egfr");
		assertThat(started).hasSize(1);
		assertThat(((UniProtSearch) started.get(0)).getSpecies()).isEqualTo(Species.MOUSE);
		assertThat(started.get(0).getSelectionRequests()).containsExactlyInAnyOrder("Trp53", "Egfr");
	}
}
