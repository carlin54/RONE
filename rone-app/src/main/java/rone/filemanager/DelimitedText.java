/*
 * RONE
 * Copyright (C) [2021] [Carlin. R. Connell]
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.

 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package rone.filemanager;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Reads and writes delimited text: comma-separated values (RFC 4180) and tab-separated
 * values.
 *
 * <p>Reading is lenient, because files come from many tools:
 * <ul>
 * <li>A field that starts with {@code "} is quoted. Inside it, {@code ""} is one quote,
 *     and separators and line breaks are part of the value.</li>
 * <li>A quote anywhere else is an ordinary character.</li>
 * <li>Line endings may be {@code \r\n}, {@code \n} or {@code \r}.</li>
 * <li>Blank lines are skipped. A UTF-8 byte order mark is ignored.</li>
 * <li>An unterminated quoted field runs to the end of the input.</li>
 * </ul>
 *
 * <p>Writing quotes a field only when it must: when it contains the separator, a quote,
 * a line break, or starts or ends with a space. {@code null} is written as an empty field.
 * Records end with {@code \r\n}.
 */
public final class DelimitedText {

	public static final char COMMA = ',';
	public static final char TAB = '\t';
	private static final char QUOTE = '"';
	private static final String LINE_END = "\r\n";

	private DelimitedText() {
	}

	/** Parses a whole file (UTF-8). */
	public static List<String[]> read(Path file, char separator) throws IOException {
		try (BufferedReader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
			return read(reader, separator);
		}
	}

	/** Parses text into records. */
	public static List<String[]> parse(String text, char separator) {
		try {
			return read(new java.io.StringReader(text), separator);
		} catch (IOException e) {
			throw new IllegalStateException("StringReader cannot fail", e);
		}
	}

	/** Parses everything the reader returns into records. The reader is not closed. */
	public static List<String[]> read(Reader input, char separator) throws IOException {
		Reader reader = input.markSupported() ? input : new BufferedReader(input);
		if (separator == QUOTE || separator == '\r' || separator == '\n') {
			throw new IllegalArgumentException("Invalid separator: " + (int) separator);
		}
		List<String[]> records = new ArrayList<>();
		List<String> fields = new ArrayList<>();
		StringBuilder field = new StringBuilder();
		boolean inQuotes = false;
		boolean fieldStarted = false;   // any character (or a quote) seen for this field
		boolean recordStarted = false;  // any character seen on this record
		boolean first = true;

		int c;
		while ((c = reader.read()) != -1) {
			char ch = (char) c;
			if (first) {
				first = false;
				if (ch == '\uFEFF') {
					continue;
				}
			}
			if (inQuotes) {
				if (ch == QUOTE) {
					reader.mark(1);
					int next = reader.read();
					if (next == QUOTE) {
						field.append(QUOTE);
					} else {
						inQuotes = false;
						if (next != -1) {
							reader.reset();
						}
					}
				} else {
					field.append(ch);
				}
				continue;
			}
			if (ch == separator) {
				fields.add(field.toString());
				field.setLength(0);
				fieldStarted = false;
				recordStarted = true;
			} else if (ch == '\r' || ch == '\n') {
				if (ch == '\r') {
					reader.mark(1);
					int next = reader.read();
					if (next != '\n' && next != -1) {
						reader.reset();
					}
				}
				if (recordStarted || fieldStarted) {
					fields.add(field.toString());
					records.add(fields.toArray(new String[0]));
				}
				fields.clear();
				field.setLength(0);
				fieldStarted = false;
				recordStarted = false;
			} else if (ch == QUOTE && !fieldStarted) {
				inQuotes = true;
				fieldStarted = true;
				recordStarted = true;
			} else {
				field.append(ch);
				fieldStarted = true;
				recordStarted = true;
			}
		}
		if (recordStarted || fieldStarted) {
			fields.add(field.toString());
			records.add(fields.toArray(new String[0]));
		}
		return records;
	}

	/**
	 * Reads a delimited file as a table. With {@code firstRowIsHeader} the first record
	 * gives the column names; otherwise columns are named {@code Column 1}, {@code Column 2}...
	 */
	public static TableData readTable(Path file, char separator, boolean firstRowIsHeader) throws IOException {
		List<String[]> records = read(file, separator);
		return toTable(records, firstRowIsHeader);
	}

	static TableData toTable(List<String[]> records, boolean firstRowIsHeader) {
		String[] headers = null;
		List<String[]> rows = records;
		if (firstRowIsHeader && !records.isEmpty()) {
			headers = records.get(0);
			rows = records.subList(1, records.size());
		}
		return TableData.rectangular(headers, rows);
	}

	/** Formats one field, quoting it if needed. */
	public static String escape(Object value, char separator) {
		if (value == null) {
			return "";
		}
		String text = value.toString();
		boolean mustQuote = text.indexOf(separator) >= 0
				|| text.indexOf(QUOTE) >= 0
				|| text.indexOf('\n') >= 0
				|| text.indexOf('\r') >= 0
				|| (!text.isEmpty() && (text.charAt(0) == ' ' || text.charAt(text.length() - 1) == ' '));
		if (!mustQuote) {
			return text;
		}
		return QUOTE + text.replace("\"", "\"\"") + QUOTE;
	}

	/** Writes one record followed by a line end. */
	public static void writeRecord(Writer writer, Object[] record, char separator) throws IOException {
		for (int i = 0; i < record.length; i++) {
			if (i > 0) {
				writer.write(separator);
			}
			writer.write(escape(record[i], separator));
		}
		writer.write(LINE_END);
	}

	/**
	 * Writes a table to a file (UTF-8), replacing it if it exists. {@code headers} may be
	 * {@code null} to write rows only.
	 */
	public static void write(Path file, char separator, Object[] headers, List<Object[]> rows) throws IOException {
		try (BufferedWriter writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
			write(writer, separator, headers, rows);
		}
	}

	public static void write(Writer writer, char separator, Object[] headers, List<Object[]> rows) throws IOException {
		if (headers != null) {
			writeRecord(writer, headers, separator);
		}
		for (Object[] row : rows) {
			writeRecord(writer, row, separator);
		}
		writer.flush();
	}
}
