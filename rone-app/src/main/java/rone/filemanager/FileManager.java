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
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * File import and export used by the menus and by Garuda import.
 */
public final class FileManager {

	/** The formats offered by File &gt; Import &gt; from File. */
	public enum ImportFormat {
		CSV("CSV", DelimitedText.COMMA),
		TAB_DELIMITED("Tab Delimited Text", DelimitedText.TAB);

		private final String mLabel;
		private final char mSeparator;

		ImportFormat(String label, char separator) {
			mLabel = label;
			mSeparator = separator;
		}

		public String getLabel() {
			return mLabel;
		}

		public char getSeparator() {
			return mSeparator;
		}

		@Override
		public String toString() {
			return mLabel;
		}

		/** Guesses the format from a file name: {@code .tsv}/{@code .tab}/{@code .txt} are tab-delimited. */
		public static ImportFormat guess(String fileName) {
			String lower = fileName.toLowerCase(java.util.Locale.ROOT);
			if (lower.endsWith(".tsv") || lower.endsWith(".tab") || lower.endsWith(".txt")) {
				return TAB_DELIMITED;
			}
			return CSV;
		}
	}

	private FileManager() {
	}

	/** Loads a delimited file whose first row holds the column names. */
	public static TableData loadTable(File file, ImportFormat format) throws IOException {
		return DelimitedText.readTable(file.toPath(), format.getSeparator(), true);
	}

	/**
	 * Loads a delimited file with the column names given by the caller.
	 *
	 * @param skipFirstRow drop the first record (for files whose first row is a header
	 *                     that should be replaced by {@code headers})
	 */
	public static TableData loadTable(File file, char separator, String[] headers, boolean skipFirstRow) throws IOException {
		List<String[]> records = DelimitedText.read(file.toPath(), separator);
		if (skipFirstRow && !records.isEmpty()) {
			records = records.subList(1, records.size());
		}
		return TableData.rectangular(headers, records);
	}

	/**
	 * Loads a plain text file as a one-column table, one row per non-blank line.
	 *
	 * @param skipFirstLine drop the first line (a header)
	 */
	public static TableData loadLines(File file, String header, boolean skipFirstLine) throws IOException {
		List<Object[]> rows = new ArrayList<>();
		try (BufferedReader reader = Files.newBufferedReader(file.toPath(), StandardCharsets.UTF_8)) {
			String line;
			boolean first = true;
			while ((line = reader.readLine()) != null) {
				if (first) {
					first = false;
					if (line.startsWith("﻿")) {
						line = line.substring(1);
					}
					if (skipFirstLine) {
						continue;
					}
				}
				if (!line.trim().isEmpty()) {
					rows.add(new Object[] { line.trim() });
				}
			}
		}
		return new TableData(new String[] { header }, rows);
	}

	/** Writes a table as CSV (UTF-8), replacing the file if it exists. */
	public static void exportCSV(File file, Object[] headers, List<Object[]> rows) throws IOException {
		if (file == null) {
			throw new IllegalArgumentException("No file chosen");
		}
		DelimitedText.write(file.toPath(), DelimitedText.COMMA, headers, rows);
	}

	/** Writes one value per line, for sending lists to other gadgets. */
	public static Path writeLines(Path file, List<String> lines) throws IOException {
		Files.write(file, lines, StandardCharsets.UTF_8);
		return file;
	}

	/** Adds {@code .csv} when the chosen file name has no extension. */
	public static File withCsvExtension(File file) {
		String name = file.getName();
		return name.contains(".") ? file : new File(file.getParentFile(), name + ".csv");
	}
}
