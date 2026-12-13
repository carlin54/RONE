package rone.garuda;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIOException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.io.File;
import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import rone.filemanager.ImportSettings;
import rone.garuda.IncomingDataImporter.Request;
import rone.garuda.IncomingDataImporter.Result;

class IncomingDataImporterTest {

	@TempDir
	Path dir;

	private File write(String name, String content) throws Exception {
		Path p = dir.resolve(name);
		Files.writeString(p, content);
		return p.toFile();
	}

	private static ImportSettings settings(String text) throws Exception {
		Properties p = new Properties();
		p.load(new StringReader(text));
		return new ImportSettings(p);
	}

	private static final String GENE_MAPPER = """
			Garuda.GeneMapper.separator=,
			Garuda.GeneMapper.column_headers=uid, Gene, Score
			Garuda.GeneMapper.skip_header=true
			""";

	@Test
	void tableNameUsesSenderAndFormat() {
		File f = new File("x.csv");
		assertThat(new Request(f, "id", "GeneMapper", "x.csv", "csv").tableName()).isEqualTo("GeneMapper (csv)");
		assertThat(new Request(f, "id", null, "x.csv", "csv").tableName()).isEqualTo("Garuda (csv)");
		assertThat(new Request(f, "id", "S", "x.csv", " ").tableName()).isEqualTo("S (csv)");
		assertThat(new Request(new File("noext"), "id", "S", "noext", null).tableName()).isEqualTo("S");
	}

	@Test
	void requestNeedsFile() {
		assertThatNullPointerException().isThrownBy(() -> new Request(null, "a", "b", "c", "d"));
	}

	@Test
	void configuredSenderUsesSettings() throws Exception {
		File f = write("out.dat", "header,row,ignored\n1,TP53,0.9\n2,EGFR,0.5\n");
		IncomingDataImporter importer = new IncomingDataImporter(settings(GENE_MAPPER));
		Request r = new Request(f, "some-uuid", "GeneMapper", "out.dat", "dat");
		assertThat(importer.needsConfirmation(r)).isFalse();
		Result result = importer.importData(r);
		assertThat(result.tableName()).isEqualTo("GeneMapper (dat)");
		assertThat(result.data().getHeaders()).containsExactly("uid", "Gene", "Score");
		assertThat(result.data().getRows()).hasSize(2);
		assertThat(result.data().getRows().get(0)).containsExactly("1", "TP53", "0.9");
	}

	@Test
	void settingsMatchedByUuid() throws Exception {
		File f = write("p.txt", "a;b\n");
		IncomingDataImporter importer = new IncomingDataImporter(settings("""
				Garuda.1bd616c8.separator=;
				Garuda.1bd616c8.column_headers=Pathway, Species
				Garuda.1bd616c8.skip_header=false
				"""));
		Result result = importer.importData(new Request(f, "1bd616c8", "Reactome", "p.txt", "txt"));
		assertThat(result.data().getHeaders()).containsExactly("Pathway", "Species");
		assertThat(result.data().getRows().get(0)).containsExactly("a", "b");
	}

	/** Regression: an unconfigured CSV used to be given null headers and crashed. */
	@Test
	void unconfiguredCsvUsesFirstRowAsHeaders() throws Exception {
		File f = write("genes.csv", "Gene,Score\nTP53,1\n");
		IncomingDataImporter importer = new IncomingDataImporter(ImportSettings.empty());
		Request r = new Request(f, "id", "Other", "genes.csv", "csv");
		assertThat(importer.needsConfirmation(r)).isTrue();
		Result result = importer.importData(r);
		assertThat(result.data().getHeaders()).containsExactly("Gene", "Score");
		assertThat(result.data().getRows()).hasSize(1);
	}

	@Test
	void unconfiguredTsvAndTab() throws Exception {
		IncomingDataImporter importer = new IncomingDataImporter(ImportSettings.empty());
		for (String name : new String[] { "g.tsv", "g.TAB" }) {
			File f = write(name, "Gene\tScore\nTP53\t1\n");
			assertThat(importer.importData(new Request(f, "id", "S", name, null)).data().getHeaders())
					.containsExactly("Gene", "Score");
		}
	}

	@Test
	void unconfiguredTextIsOneValuePerLine() throws Exception {
		File f = write("list.txt", "TP53\nEGFR\n\nMYC\n");
		IncomingDataImporter importer = new IncomingDataImporter(ImportSettings.empty());
		Result result = importer.importData(new Request(f, "id", "S", "list.txt", "GeneList"));
		assertThat(result.data().getHeaders()).containsExactly("GeneList");
		assertThat(result.data().getRows()).extracting(row -> row[0]).containsExactly("TP53", "EGFR", "MYC");
	}

	@Test
	void textHeaderFallsBackToSenderThenValue() throws Exception {
		File f = write("list", "TP53\n");
		IncomingDataImporter importer = new IncomingDataImporter(ImportSettings.empty());
		assertThat(importer.importData(new Request(f, "id", "Sender", "list", "")).data().getHeaders()).containsExactly("Sender");
		assertThat(importer.importData(new Request(f, "id", null, "list", null)).data().getHeaders()).containsExactly("Value");
	}

	@Test
	void missingFileFailsWithIOException() {
		IncomingDataImporter importer = new IncomingDataImporter(ImportSettings.empty());
		File missing = dir.resolve("gone.csv").toFile();
		assertThatIOException().isThrownBy(() -> importer.importData(new Request(missing, "id", "S", "gone.csv", "csv")))
				.withMessageContaining("does not exist");
	}

	@Test
	void extension() {
		assertThat(IncomingDataImporter.extension("a.CSV")).isEqualTo("csv");
		assertThat(IncomingDataImporter.extension("a.b.tsv")).isEqualTo("tsv");
		assertThat(IncomingDataImporter.extension("none")).isEmpty();
		assertThat(IncomingDataImporter.extension("trailing.")).isEmpty();
	}

	@Test
	void settingsRequired() {
		assertThatNullPointerException().isThrownBy(() -> new IncomingDataImporter(null));
	}
}
