package rone.filemanager;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ImportSettingsTest {

	private static ImportSettings parse(String text) throws Exception {
		Properties p = new Properties();
		p.load(new StringReader(text));
		return new ImportSettings(p);
	}

	@Test
	void readsAllThreeEntries() throws Exception {
		ImportSettings s = parse("""
				Garuda.GeneMapper.separator=,
				Garuda.GeneMapper.column_headers=uid,Gene,NM
				Garuda.GeneMapper.skip_header=true
				""");
		ImportSettings.Setting setting = s.find("GeneMapper").orElseThrow();
		assertThat(setting.key()).isEqualTo("GeneMapper");
		assertThat(setting.columnHeaders()).containsExactly("uid", "Gene", "NM");
		assertThat(setting.separator()).isEqualTo(',');
		assertThat(setting.skipHeader()).isTrue();
		assertThat(setting.columnHeadersArray()).containsExactly("uid", "Gene", "NM");
	}

	@Test
	void oldSpellingOfSeparatorStillWorks() throws Exception {
		ImportSettings s = parse("""
				Garuda.X.seperator=;
				Garuda.X.column_headers=A
				Garuda.X.skip_header=false
				""");
		assertThat(s.find("X").orElseThrow().separator()).isEqualTo(';');
	}

	@Test
	void newSpellingWinsOverOld() throws Exception {
		ImportSettings s = parse("""
				Garuda.X.seperator=;
				Garuda.X.separator=|
				Garuda.X.column_headers=A
				Garuda.X.skip_header=false
				""");
		assertThat(s.find("X").orElseThrow().separator()).isEqualTo('|');
	}

	/** Regression: the old code used Boolean.getBoolean, which reads system properties, so skip_header was always false. */
	@Test
	void skipHeaderTrueIsHonoured() throws Exception {
		ImportSettings s = parse("""
				Garuda.X.separator=,
				Garuda.X.column_headers=A
				Garuda.X.skip_header= TRUE
				""");
		assertThat(s.find("X").orElseThrow().skipHeader()).isTrue();
	}

	/** Regression: header names after ", " kept their leading space. */
	@Test
	void headersAreTrimmed() throws Exception {
		ImportSettings s = parse("""
				Garuda.X.separator=,
				Garuda.X.column_headers=Pathway, Species,  Coverage (%) ,PVal
				Garuda.X.skip_header=false
				""");
		assertThat(s.find("X").orElseThrow().columnHeaders()).containsExactly("Pathway", "Species", "Coverage (%)", "PVal");
	}

	@Test
	void missingEntryMeansNoSetting() throws Exception {
		ImportSettings s = parse("""
				Garuda.X.separator=,
				Garuda.X.column_headers=A
				""");
		assertThat(s.find("X")).isEmpty();
		assertThat(s.find("Nope")).isEmpty();
	}

	@Test
	void unusableSeparatorMeansNoSetting() throws Exception {
		ImportSettings s = parse("""
				Garuda.X.separator=abc
				Garuda.X.column_headers=A
				Garuda.X.skip_header=false
				""");
		assertThat(s.find("X")).isEmpty();
	}

	@Test
	void tabEscapeInPropertiesFileGivesTab() throws Exception {
		ImportSettings s = parse("""
				Garuda.X.separator=\\t
				Garuda.X.column_headers=A
				Garuda.X.skip_header=false
				""");
		assertThat(s.find("X").orElseThrow().separator()).isEqualTo('\t');
	}

	@Test
	void findForPrefersIdThenName() throws Exception {
		ImportSettings s = parse("""
				Garuda.id-1.separator=,
				Garuda.id-1.column_headers=ById
				Garuda.id-1.skip_header=false
				Garuda.Name.separator=,
				Garuda.Name.column_headers=ByName
				Garuda.Name.skip_header=false
				""");
		assertThat(s.findFor("id-1", "Name").orElseThrow().columnHeaders()).containsExactly("ById");
		assertThat(s.findFor("other", "Name").orElseThrow().columnHeaders()).containsExactly("ByName");
		assertThat(s.findFor(null, "Name").orElseThrow().columnHeaders()).containsExactly("ByName");
		assertThat(s.findFor("other", null)).isEmpty();
		assertThat(s.findFor(null, null)).isEmpty();
	}

	@Test
	void loadMissingFileGivesEmptySettings(@TempDir Path dir) throws Exception {
		assertThat(ImportSettings.load(dir.resolve("none.txt")).find("X")).isEmpty();
		assertThat(ImportSettings.empty().find("X")).isEmpty();
	}

	@Test
	void loadReadsUtf8File(@TempDir Path dir) throws Exception {
		Path file = dir.resolve("config.txt");
		Files.writeString(file, """
				# comment
				Garuda.Gène.separator=,
				Garuda.Gène.column_headers=Ünïcode
				Garuda.Gène.skip_header=false
				""", StandardCharsets.UTF_8);
		assertThat(ImportSettings.load(file).find("Gène").orElseThrow().columnHeaders()).containsExactly("Ünïcode");
	}

	@Test
	void theShippedConfigFileParses() throws Exception {
		Path shipped = Path.of("..", "rone-gadget", "src", "gadget", "config.txt");
		assertThat(shipped).exists();
		ImportSettings s = ImportSettings.load(shipped);
		ImportSettings.Setting gm = s.find("GeneMapper").orElseThrow();
		assertThat(gm.skipHeader()).isTrue();
		assertThat(gm.columnHeaders()).contains("Gene", "Pareto").doesNotContain(" Gene");
	}

	@Test
	void parseHeadersEdgeCases() {
		assertThat(ImportSettings.parseHeaders("")).isEmpty();
		assertThat(ImportSettings.parseHeaders("  ")).isEmpty();
		assertThat(ImportSettings.parseHeaders("A")).isEqualTo(List.of("A"));
		assertThat(ImportSettings.parseHeaders("A,,B")).containsExactly("A", "", "B");
		assertThat(ImportSettings.parseHeaders("A,")).containsExactly("A", "");
	}

	@ParameterizedTest
	@CsvSource(delimiter = '#', value = {
			"',' # 44", "';' # 59", "'|' # 124", "tab # 9", "TAB # 9", "'\\t' # 9", "comma # 44", "semicolon # 59",
			"pipe # 124", "' , ' # 44", "' x ' # 120" })
	void parseSeparatorAcceptedValues(String input, int expected) {
		assertThat(ImportSettings.parseSeparator(input)).isEqualTo((char) expected);
	}

	@Test
	void parseSeparatorRejects() {
		assertThat(ImportSettings.parseSeparator("ab")).isNull();
		assertThat(ImportSettings.parseSeparator("")).isNull();
		assertThat(ImportSettings.parseSeparator("space bar")).isNull();
	}

	@Test
	void singleSpaceIsAValidSeparator() {
		assertThat(ImportSettings.parseSeparator(" ")).isEqualTo(' ');
	}
}
