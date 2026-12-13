package rone.filemanager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.Reader;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

class DelimitedTextTest {

	private static List<List<String>> parse(String text) {
		return asLists(DelimitedText.parse(text, ','));
	}

	private static List<List<String>> asLists(List<String[]> records) {
		List<List<String>> result = new ArrayList<>();
		for (String[] record : records) {
			result.add(Arrays.asList(record));
		}
		return result;
	}

	@Nested
	class Reading {

		@Test
		void simpleRecords() {
			assertThat(parse("a,b,c\n1,2,3\n")).containsExactly(List.of("a", "b", "c"), List.of("1", "2", "3"));
		}

		@Test
		void noTrailingNewline() {
			assertThat(parse("a,b\n1,2")).containsExactly(List.of("a", "b"), List.of("1", "2"));
		}

		@ParameterizedTest
		@ValueSource(strings = { "a,b\r\n1,2\r\n", "a,b\n1,2\n", "a,b\r1,2\r" })
		void anyLineEnding(String text) {
			assertThat(parse(text)).containsExactly(List.of("a", "b"), List.of("1", "2"));
		}

		@Test
		void quotedFieldWithComma() {
			assertThat(parse("\"Smith, J\",42\n")).containsExactly(List.of("Smith, J", "42"));
		}

		@Test
		void escapedQuote() {
			assertThat(parse("\"say \"\"hi\"\"\",x\n")).containsExactly(List.of("say \"hi\"", "x"));
		}

		@Test
		void quotedFieldWithLineBreak() {
			assertThat(parse("\"line 1\nline 2\",x\ny,z\n"))
					.containsExactly(List.of("line 1\nline 2", "x"), List.of("y", "z"));
		}

		@Test
		void quoteInsideUnquotedFieldIsLiteral() {
			assertThat(parse("5\"UTR,3'UTR\n")).containsExactly(List.of("5\"UTR", "3'UTR"));
		}

		@Test
		void textAfterClosingQuoteIsKept() {
			assertThat(parse("\"ab\"c,d\n")).containsExactly(List.of("abc", "d"));
		}

		@Test
		void emptyFields() {
			assertThat(parse(",,\na,,b\n")).containsExactly(List.of("", "", ""), List.of("a", "", "b"));
		}

		@Test
		void emptyQuotedField() {
			assertThat(parse("\"\",x\n")).containsExactly(List.of("", "x"));
		}

		@Test
		void blankLinesAreSkipped() {
			assertThat(parse("a\n\n\nb\n\n")).containsExactly(List.of("a"), List.of("b"));
		}

		@Test
		void emptyInput() {
			assertThat(parse("")).isEmpty();
			assertThat(parse("\n\n")).isEmpty();
		}

		@Test
		void byteOrderMarkIsIgnored() {
			assertThat(parse("﻿Gene,Score\n")).containsExactly(List.of("Gene", "Score"));
		}

		@Test
		void unterminatedQuoteRunsToEnd() {
			assertThat(parse("\"open,still open\nmore")).containsExactly(List.of("open,still open\nmore"));
		}

		@Test
		void whitespaceIsKept() {
			assertThat(parse(" a , b \n")).containsExactly(List.of(" a ", " b "));
		}

		@Test
		void raggedRowsAreReturnedAsIs() {
			assertThat(parse("a,b,c\n1\n1,2,3,4\n"))
					.containsExactly(List.of("a", "b", "c"), List.of("1"), List.of("1", "2", "3", "4"));
		}

		@Test
		void unicode() {
			assertThat(parse("α-synuclein,β\n日本,✓\n")).containsExactly(List.of("α-synuclein", "β"), List.of("日本", "✓"));
		}

		@Test
		void tabSeparated() {
			assertThat(asLists(DelimitedText.parse("a\tb, c\n1\t2\n", '\t')))
					.containsExactly(List.of("a", "b, c"), List.of("1", "2"));
		}

		@Test
		void otherSeparators() {
			assertThat(asLists(DelimitedText.parse("a;b|c\n", ';'))).containsExactly(List.of("a", "b|c"));
			assertThat(asLists(DelimitedText.parse("a;b|c\n", '|'))).containsExactly(List.of("a;b", "c"));
		}

		@ParameterizedTest
		@ValueSource(chars = { '"', '\n', '\r' })
		void invalidSeparatorsAreRejected(char separator) {
			assertThatThrownBy(() -> DelimitedText.parse("x", separator)).isInstanceOf(IllegalArgumentException.class);
		}

		@Test
		void readerWithoutMarkSupportWorks() throws IOException {
			Reader reader = new Reader() {
				private final Reader inner = new java.io.StringReader("\"a\"\"b\",c\r\nd");

				@Override
				public int read(char[] cbuf, int off, int len) throws IOException {
					return inner.read(cbuf, off, len);
				}

				@Override
				public void close() throws IOException {
					inner.close();
				}
			};
			assertThat(asLists(DelimitedText.read(reader, ','))).containsExactly(List.of("a\"b", "c"), List.of("d"));
		}

		@Test
		void largeInput() {
			StringBuilder text = new StringBuilder("Gene,Value\n");
			for (int i = 0; i < 50_000; i++) {
				text.append("G").append(i).append(',').append(i).append('\n');
			}
			List<String[]> records = DelimitedText.parse(text.toString(), ',');
			assertThat(records).hasSize(50_001);
			assertThat(records.get(50_000)).containsExactly("G49999", "49999");
		}
	}

	@Nested
	class Tables {

		@Test
		void firstRowAsHeaders(@TempDir Path dir) throws IOException {
			Path file = dir.resolve("t.csv");
			Files.writeString(file, "Gene,Score\nTP53,1\nEGFR,2\n");
			TableData table = DelimitedText.readTable(file, ',', true);
			assertThat(table.getHeaders()).containsExactly("Gene", "Score");
			assertThat(table.getRowCount()).isEqualTo(2);
			assertThat(table.getCell(1, 0)).isEqualTo("EGFR");
		}

		@Test
		void withoutHeaderRowColumnsAreNumbered(@TempDir Path dir) throws IOException {
			Path file = dir.resolve("t.csv");
			Files.writeString(file, "TP53,1\nEGFR,2\n");
			TableData table = DelimitedText.readTable(file, ',', false);
			assertThat(table.getHeaders()).containsExactly("Column 1", "Column 2");
			assertThat(table.getRowCount()).isEqualTo(2);
		}

		@Test
		void raggedRowsArePadded(@TempDir Path dir) throws IOException {
			Path file = dir.resolve("t.csv");
			Files.writeString(file, "A,B\n1\n1,2,3\n");
			TableData table = DelimitedText.readTable(file, ',', true);
			assertThat(table.getHeaders()).containsExactly("A", "B", "Column 3");
			assertThat(table.getRows().get(0)).containsExactly("1", null, null);
			assertThat(table.getRows().get(1)).containsExactly("1", "2", "3");
		}

		@Test
		void emptyFileGivesEmptyTable(@TempDir Path dir) throws IOException {
			Path file = dir.resolve("t.csv");
			Files.writeString(file, "");
			TableData table = DelimitedText.readTable(file, ',', true);
			assertThat(table.getColumnCount()).isZero();
			assertThat(table.getRowCount()).isZero();
		}

		@Test
		void headerOnlyFile(@TempDir Path dir) throws IOException {
			Path file = dir.resolve("t.csv");
			Files.writeString(file, "A,B\n");
			TableData table = DelimitedText.readTable(file, ',', true);
			assertThat(table.getHeaders()).containsExactly("A", "B");
			assertThat(table.getRowCount()).isZero();
		}

		@Test
		void fileIsReadAsUtf8(@TempDir Path dir) throws IOException {
			Path file = dir.resolve("t.csv");
			Files.write(file, "Gène\nµ\n".getBytes(StandardCharsets.UTF_8));
			TableData table = DelimitedText.readTable(file, ',', true);
			assertThat(table.getHeaders()).containsExactly("Gène");
			assertThat(table.getCell(0, 0)).isEqualTo("µ");
		}
	}

	@Nested
	class Writing {

		static Stream<Arguments> escapes() {
			return Stream.of(
					Arguments.of("plain", "plain"),
					Arguments.of("", ""),
					Arguments.of(null, ""),
					Arguments.of("a,b", "\"a,b\""),
					Arguments.of("say \"hi\"", "\"say \"\"hi\"\"\""),
					Arguments.of("two\nlines", "\"two\nlines\""),
					Arguments.of("cr\rhere", "\"cr\rhere\""),
					Arguments.of(" padded", "\" padded\""),
					Arguments.of("padded ", "\"padded \""),
					Arguments.of(42, "42"),
					Arguments.of("tab\there", "tab\there"));
		}

		@ParameterizedTest
		@MethodSource("escapes")
		void escape(Object value, String expected) {
			assertThat(DelimitedText.escape(value, ',')).isEqualTo(expected);
		}

		@Test
		void tabIsQuotedWhenItIsTheSeparator() {
			assertThat(DelimitedText.escape("a\tb", '\t')).isEqualTo("\"a\tb\"");
			assertThat(DelimitedText.escape("a,b", '\t')).isEqualTo("a,b");
		}

		@Test
		void writesHeadersAndRowsWithCrLf() throws IOException {
			StringWriter out = new StringWriter();
			List<Object[]> rows = new ArrayList<>();
			rows.add(new Object[] { "TP53", 1 });
			rows.add(new Object[] { "Smith, J", null });
			DelimitedText.write(out, ',', new Object[] { "Gene", "Score" }, rows);
			assertThat(out.toString()).isEqualTo("Gene,Score\r\nTP53,1\r\n\"Smith, J\",\r\n");
		}

		@Test
		void writesRowsOnlyWhenHeadersAreNull() throws IOException {
			StringWriter out = new StringWriter();
			DelimitedText.write(out, ',', null, List.<Object[]>of(new Object[] { "x" }));
			assertThat(out.toString()).isEqualTo("x\r\n");
		}

		@Test
		void everyColumnIsWritten() throws IOException {
			// Regression: the old exporter dropped the second-to-last column of every row.
			StringWriter out = new StringWriter();
			DelimitedText.write(out, ',', new Object[] { "A", "B", "C", "D" },
					List.<Object[]>of(new Object[] { "1", "2", "3", "4" }));
			assertThat(out.toString()).isEqualTo("A,B,C,D\r\n1,2,3,4\r\n");
		}

		@Test
		void singleColumn() throws IOException {
			StringWriter out = new StringWriter();
			DelimitedText.write(out, ',', new Object[] { "A" }, List.<Object[]>of(new Object[] { "1" }));
			assertThat(out.toString()).isEqualTo("A\r\n1\r\n");
		}

		@Test
		void roundTripThroughAFile(@TempDir Path dir) throws IOException {
			List<Object[]> rows = new ArrayList<>();
			rows.add(new Object[] { "a,b", "say \"hi\"", "multi\nline", " space", "", "日本" });
			rows.add(new Object[] { "1", "2", "3", "4", "5", "6" });
			Object[] headers = { "H1", "H 2", "H,3", "H\"4", "H5", "H6" };
			Path file = dir.resolve("round.csv");
			DelimitedText.write(file, ',', headers, rows);
			TableData back = DelimitedText.readTable(file, ',', true);
			assertThat(back.getHeaders()).containsExactly("H1", "H 2", "H,3", "H\"4", "H5", "H6");
			assertThat(back.getRows().get(0)).containsExactly("a,b", "say \"hi\"", "multi\nline", " space", "", "日本");
			assertThat(back.getRows().get(1)).containsExactly("1", "2", "3", "4", "5", "6");
		}

		@Test
		void roundTripTabSeparated(@TempDir Path dir) throws IOException {
			Path file = dir.resolve("round.tsv");
			DelimitedText.write(file, '\t', new Object[] { "A", "B" },
					List.<Object[]>of(new Object[] { "x\ty", "1,2" }));
			TableData back = DelimitedText.readTable(file, '\t', true);
			assertThat(back.getRows().get(0)).containsExactly("x\ty", "1,2");
		}
	}
}
