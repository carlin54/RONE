package rone.filemanager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import rone.filemanager.FileManager.ImportFormat;

class FileManagerTest {

	@TempDir
	Path dir;

	private File write(String name, String content) throws Exception {
		Path p = dir.resolve(name);
		Files.writeString(p, content, StandardCharsets.UTF_8);
		return p.toFile();
	}

	@ParameterizedTest
	@CsvSource({ "a.csv,CSV", "a.CSV,CSV", "a.tsv,TAB_DELIMITED", "a.TAB,TAB_DELIMITED", "a.txt,TAB_DELIMITED",
			"noext,CSV", "a.xls,CSV" })
	void guessFormat(String name, ImportFormat expected) {
		assertThat(ImportFormat.guess(name)).isEqualTo(expected);
	}

	@Test
	void formatLabelsAndSeparators() {
		assertThat(ImportFormat.CSV.getSeparator()).isEqualTo(',');
		assertThat(ImportFormat.TAB_DELIMITED.getSeparator()).isEqualTo('\t');
		assertThat(ImportFormat.CSV.toString()).isEqualTo(ImportFormat.CSV.getLabel()).isEqualTo("CSV");
		assertThat(ImportFormat.TAB_DELIMITED.getLabel()).isEqualTo("Tab Delimited Text");
	}

	/** Regression: the old CSV import split on every comma, breaking quoted fields. */
	@Test
	void loadCsvWithQuotedCommas() throws Exception {
		File f = write("a.csv", "Gene,Description\nTP53,\"tumor protein p53, a tumour suppressor\"\n");
		TableData t = FileManager.loadTable(f, ImportFormat.CSV);
		assertThat(t.getHeaders()).containsExactly("Gene", "Description");
		assertThat(t.getRows()).hasSize(1);
		assertThat(t.getRows().get(0)).containsExactly("TP53", "tumor protein p53, a tumour suppressor");
	}

	@Test
	void loadTabDelimited() throws Exception {
		File f = write("a.tsv", "Gene\tScore\r\nEGFR\t1.5\r\nMYC\t\r\n");
		TableData t = FileManager.loadTable(f, ImportFormat.TAB_DELIMITED);
		assertThat(t.getHeaders()).containsExactly("Gene", "Score");
		assertThat(t.getRows()).extracting(r -> r[0]).containsExactly("EGFR", "MYC");
	}

	@Test
	void loadWithGivenHeadersKeepsFirstRow() throws Exception {
		File f = write("a.csv", "x,y\n1,2\n");
		TableData t = FileManager.loadTable(f, ',', new String[] { "A", "B" }, false);
		assertThat(t.getHeaders()).containsExactly("A", "B");
		assertThat(t.getRows()).hasSize(2);
	}

	@Test
	void loadWithGivenHeadersSkipsFirstRow() throws Exception {
		File f = write("a.csv", "x,y\n1,2\n");
		TableData t = FileManager.loadTable(f, ',', new String[] { "A", "B" }, true);
		assertThat(t.getRows()).hasSize(1);
		assertThat(t.getRows().get(0)).containsExactly("1", "2");
	}

	@Test
	void loadWithGivenHeadersOnEmptyFile() throws Exception {
		File f = write("a.csv", "");
		TableData t = FileManager.loadTable(f, ',', new String[] { "A" }, true);
		assertThat(t.getHeaders()).containsExactly("A");
		assertThat(t.getRows()).isEmpty();
	}

	@Test
	void loadWithFewerHeadersThanCellsAddsColumns() throws Exception {
		File f = write("a.csv", "1,2,3\n");
		TableData t = FileManager.loadTable(f, ',', new String[] { "A" }, false);
		assertThat(t.getHeaders()).hasSize(3).startsWith("A");
	}

	/** Regression: the old loadTextFile kept the header when asked to skip it and vice versa. */
	@Test
	void loadLinesSkipsHeaderOnlyWhenAsked() throws Exception {
		File f = write("genes.txt", "Gene\nTP53\n\n  EGFR  \nMYC");
		assertThat(FileManager.loadLines(f, "G", true).getRows()).extracting(r -> r[0]).containsExactly("TP53", "EGFR", "MYC");
		assertThat(FileManager.loadLines(f, "G", false).getRows()).extracting(r -> r[0])
				.containsExactly("Gene", "TP53", "EGFR", "MYC");
		assertThat(FileManager.loadLines(f, "G", false).getHeaders()).containsExactly("G");
	}

	@Test
	void loadLinesDropsByteOrderMark() throws Exception {
		File f = write("bom.txt", "\uFEFFTP53\nEGFR\n");
		assertThat(FileManager.loadLines(f, "G", false).getRows()).extracting(r -> r[0]).containsExactly("TP53", "EGFR");
	}

	@Test
	void loadLinesEmptyFile() throws Exception {
		assertThat(FileManager.loadLines(write("e.txt", ""), "G", true).getRows()).isEmpty();
	}

	/** Regression: the old export dropped the second-to-last column and did not quote. */
	@Test
	void exportKeepsEveryColumnAndQuotes() throws Exception {
		File f = dir.resolve("out.csv").toFile();
		List<Object[]> rows = new ArrayList<>();
		rows.add(new Object[] { "TP53", "a, b", "say \"hi\"", "last" });
		FileManager.exportCSV(f, new Object[] { "A", "B", "C", "D" }, rows);
		String text = Files.readString(f.toPath());
		assertThat(text).isEqualTo("A,B,C,D\r\nTP53,\"a, b\",\"say \"\"hi\"\"\",last\r\n");
	}

	/** Regression: null cells crashed the old export. */
	@Test
	void exportWritesNullAsEmpty() throws Exception {
		File f = dir.resolve("out.csv").toFile();
		List<Object[]> rows = new ArrayList<>();
		rows.add(new Object[] { null, "x" });
		FileManager.exportCSV(f, new Object[] { "A", "B" }, rows);
		assertThat(Files.readString(f.toPath())).isEqualTo("A,B\r\n,x\r\n");
	}

	/** Regression: cancelling the save dialog passed null and crashed. */
	@Test
	void exportToNullFileIsRejectedClearly() {
		assertThatIllegalArgumentException().isThrownBy(() -> FileManager.exportCSV(null, new Object[0], List.of()));
	}

	@Test
	void exportThenImportRoundTrips() throws Exception {
		File f = dir.resolve("rt.csv").toFile();
		List<Object[]> rows = new ArrayList<>();
		rows.add(new Object[] { "multi\nline", "comma,cell", "  spaced  ", "ünï" });
		rows.add(new Object[] { "", "\"", "x", "y" });
		FileManager.exportCSV(f, new Object[] { "A", "B", "C", "D" }, rows);
		TableData back = FileManager.loadTable(f, ImportFormat.CSV);
		assertThat(back.getHeaders()).containsExactly("A", "B", "C", "D");
		assertThat(back.getRows().get(0)).containsExactly("multi\nline", "comma,cell", "  spaced  ", "ünï");
		assertThat(back.getRows().get(1)).containsExactly("", "\"", "x", "y");
	}

	@Test
	void exportReplacesExistingFile() throws Exception {
		File f = write("out.csv", "old content that is much longer than the new content");
		FileManager.exportCSV(f, new Object[] { "A" }, List.of());
		assertThat(Files.readString(f.toPath())).isEqualTo("A\r\n");
	}

	@Test
	void writeLines() throws Exception {
		Path p = FileManager.writeLines(dir.resolve("l.txt"), List.of("TP53", "EGFR"));
		assertThat(Files.readAllLines(p)).containsExactly("TP53", "EGFR");
	}

	@Test
	void csvExtensionAddedOnlyWhenMissing() {
		File parent = dir.toFile();
		assertThat(FileManager.withCsvExtension(new File(parent, "out")).getName()).isEqualTo("out.csv");
		assertThat(FileManager.withCsvExtension(new File(parent, "out.txt")).getName()).isEqualTo("out.txt");
		assertThat(FileManager.withCsvExtension(new File(parent, "out")).getParentFile()).isEqualTo(parent);
	}
}
