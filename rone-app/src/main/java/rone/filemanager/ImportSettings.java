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

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Properties;

/**
 * Import settings for data that other Garuda gadgets send to RONE, read from
 * {@code config.txt}. Each sending gadget is identified by its UUID (preferred) or its
 * name, and has three entries:
 *
 * <pre>
 * Garuda.&lt;key&gt;.column_headers=Gene, Cluster, Score
 * Garuda.&lt;key&gt;.separator=,
 * Garuda.&lt;key&gt;.skip_header=true
 * </pre>
 *
 * <p>{@code separator} is one character; use {@code \t} for tab. The older spelling
 * {@code seperator} is still accepted. {@code column_headers} is always comma-separated,
 * and each name is trimmed. {@code skip_header=true} drops the first line of the data.
 */
public final class ImportSettings {

	public static final String PREFIX = "Garuda.";
	public static final String COLUMN_HEADERS = "column_headers";
	public static final String SEPARATOR = "separator";
	public static final String SEPARATOR_OLD_SPELLING = "seperator";
	public static final String SKIP_HEADER = "skip_header";

	/** The settings for one sending gadget. */
	public static final class Setting {
		private final String mKey;
		private final List<String> mColumnHeaders;
		private final char mSeparator;
		private final boolean mSkipHeader;

		public Setting(String key, List<String> columnHeaders, char separator, boolean skipHeader) {
			this.mKey = Objects.requireNonNull(key, "key");
			this.mColumnHeaders = Collections.unmodifiableList(new ArrayList<>(columnHeaders));
			this.mSeparator = separator;
			this.mSkipHeader = skipHeader;
		}

		public String key() {
			return mKey;
		}

		public List<String> columnHeaders() {
			return mColumnHeaders;
		}

		public char separator() {
			return mSeparator;
		}

		public boolean skipHeader() {
			return mSkipHeader;
		}

		public String[] columnHeadersArray() {
			return mColumnHeaders.toArray(new String[0]);
		}

		@Override
		public boolean equals(Object o) {
			if (!(o instanceof Setting)) {
				return false;
			}
			Setting other = (Setting) o;
			return mKey.equals(other.mKey) && mColumnHeaders.equals(other.mColumnHeaders)
					&& mSeparator == other.mSeparator && mSkipHeader == other.mSkipHeader;
		}

		@Override
		public int hashCode() {
			return Objects.hash(mKey, mColumnHeaders, mSeparator, mSkipHeader);
		}

		@Override
		public String toString() {
			return "Setting[key=" + mKey + ", columnHeaders=" + mColumnHeaders + ", separator=" + mSeparator
					+ ", skipHeader=" + mSkipHeader + "]";
		}
	}

	private final Properties mProperties;

	public ImportSettings(Properties properties) {
		this.mProperties = Objects.requireNonNull(properties, "properties");
	}

	/** Reads settings from a file. A missing file gives empty settings. */
	public static ImportSettings load(Path configFile) throws IOException {
		Properties properties = new Properties();
		if (Files.isRegularFile(configFile)) {
			try (Reader reader = Files.newBufferedReader(configFile, StandardCharsets.UTF_8)) {
				properties.load(reader);
			}
		}
		return new ImportSettings(properties);
	}

	public static ImportSettings empty() {
		return new ImportSettings(new Properties());
	}

	/**
	 * Settings for a sender, looked up by ID first and then by name.
	 */
	public Optional<Setting> findFor(String senderId, String senderName) {
		Optional<Setting> byId = senderId == null ? Optional.empty() : find(senderId);
		if (byId.isPresent()) {
			return byId;
		}
		return senderName == null ? Optional.empty() : find(senderName);
	}

	/**
	 * Settings stored under {@code key}. Empty if any of the three entries is missing or
	 * the separator is not a single character.
	 */
	public Optional<Setting> find(String key) {
		String headers = get(key, COLUMN_HEADERS);
		String separator = get(key, SEPARATOR);
		if (separator == null) {
			separator = get(key, SEPARATOR_OLD_SPELLING);
		}
		String skipHeader = get(key, SKIP_HEADER);
		if (headers == null || separator == null || skipHeader == null) {
			return Optional.empty();
		}
		Character separatorChar = parseSeparator(separator);
		if (separatorChar == null) {
			return Optional.empty();
		}
		return Optional.of(new Setting(key, parseHeaders(headers), separatorChar,
				Boolean.parseBoolean(skipHeader.trim())));
	}

	private String get(String key, String name) {
		return mProperties.getProperty(PREFIX + key + "." + name);
	}

	/** Splits a comma-separated header list and trims each name. */
	public static List<String> parseHeaders(String headers) {
		List<String> result = new ArrayList<>();
		for (String header : headers.split(",", -1)) {
			result.add(header.trim());
		}
		if (result.size() == 1 && result.get(0).isEmpty()) {
			return Collections.emptyList();
		}
		return result;
	}

	/**
	 * Turns the configured separator into one character. Accepts a single character,
	 * or the words {@code tab}, {@code comma}, {@code semicolon} and {@code pipe}.
	 *
	 * @return the separator, or {@code null} if the value is not usable
	 */
	public static Character parseSeparator(String value) {
		if (value.length() == 1) {
			return value.charAt(0);
		}
		switch (value.trim().toLowerCase(Locale.ROOT)) {
			case "tab":
			case "\\t":
				return '\t';
			case "comma":
				return ',';
			case "semicolon":
				return ';';
			case "pipe":
				return '|';
			default:
				String trimmed = value.trim();
				return trimmed.length() == 1 ? trimmed.charAt(0) : null;
		}
	}
}
