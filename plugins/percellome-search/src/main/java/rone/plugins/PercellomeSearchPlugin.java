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
package rone.plugins;

import java.io.IOException;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONTokener;
import org.pf4j.Extension;
import org.pf4j.PluginWrapper;

/**
 * Looks up Affymetrix probe sets and their gene annotations in the Percellome
 * toxicogenomics database (National Institute of Health Sciences, Japan), using the
 * PercellomeWeb REST API documented in https://www.nihs.go.jp/tox/file/PercellomeWebAPI.pdf:
 * <ul>
 * <li>{@code tools/psid/{species}/{keyword}}: probe sets whose gene name starts with keyword</li>
 * <li>{@code tools/geneinfo/{species}/{probeSetId}}: gene symbol and GO annotations of a probe set</li>
 * </ul>
 *
 * <p>As of December 2026 the database is offline ("unavailable due to a system update" on
 * https://www.nihs.go.jp/tox/percellome.html) and its host name no longer resolves. The
 * plugin reports that clearly instead of hanging.
 */
public class PercellomeSearchPlugin extends SearchPlugin {

	@SuppressWarnings("deprecation")
	public PercellomeSearchPlugin(PluginWrapper wrapper) {
		super(wrapper);
	}

	@Extension(ordinal = 9)
	public static class PercellomeSearchExtension extends SearchExtension {

		/** Asks which species to search. Returns null if the user cancels. */
		PercellomeSearch.Species askSpecies() {
			Object answer = JOptionPane.showInputDialog(
					java.awt.KeyboardFocusManager.getCurrentKeyboardFocusManager().getActiveWindow(), "Species:", "Percellome", JOptionPane.PLAIN_MESSAGE, null,
					PercellomeSearch.Species.values(), PercellomeSearch.Species.Mouse);
			return (PercellomeSearch.Species) answer;
		}

		private JMenuItem item(String text, String name, PercellomeSearch.SearchMode mode) {
			JMenuItem item = new JMenuItem(text);
			item.setName(name);
			item.addActionListener(e -> {
				Selection selection = getCallback().getSelection();
				if (selection.isEmpty()) {
					return;
				}
				PercellomeSearch.Species species = askSpecies();
				if (species == null) {
					return;
				}
				Search search = new PercellomeSearch(mode, species);
				search.setUniqueSearchRequests(selection.toObjectArray());
				getCallback().startSearch(search);
			});
			return item;
		}

		@Override
		public JMenu getMenu() {
			JMenu menu = new JMenu("Percellome");
			menu.setName("plugin:percellome");
			menu.add(item("with Probe (Affy IDs)", "plugin:percellome:probes", PercellomeSearch.SearchMode.WITH_PROBE_IDS));
			menu.add(item("with Gene Symbols", "plugin:percellome:genes", PercellomeSearch.SearchMode.WITH_GENE_SYMBOLS));
			return menu;
		}
	}

	public static class PercellomeSearch extends Search {

		public static final String TITLE = "Percellome";
		public static final String DEFAULT_BASE_URL = "http://percellome.nihs.go.jp/PDBR/v1.dll/ds/rest/tools";
		/** System property that replaces {@link #DEFAULT_BASE_URL}, e.g. if Percellome comes back at a new address. */
		public static final String URL_PROPERTY = "rone.percellome.url";

		public static final String[] COLUMNS_WITH_PROBE_IDS = {
				"Probe (Affy ID)",
				"Gene Symbol",
				"Biological Function",
				"Cellular Function",
				"Molecular Function" };

		public static final String[] COLUMNS_WITH_GENE_SYMBOLS = {
				"Gene Symbol",
				"Probe (Affy ID)",
				"Found Gene Symbol" };

		public enum SearchMode {
			WITH_GENE_SYMBOLS,
			WITH_PROBE_IDS
		}

		public enum Species {
			Mouse,
			Rat,
			Human;

			String path() {
				return name().toLowerCase(Locale.ROOT);
			}
		}

		public static String[] columnsFor(SearchMode searchMode) {
			return searchMode == SearchMode.WITH_PROBE_IDS ? COLUMNS_WITH_PROBE_IDS.clone() : COLUMNS_WITH_GENE_SYMBOLS.clone();
		}

		/** @deprecated use {@link #columnsFor(SearchMode)} */
		@Deprecated
		public static String[] GET_COLUMNS(SearchMode searchMode) {
			return columnsFor(searchMode);
		}

		private final SearchMode mSearchMode;
		private final Species mSpecies;
		private final WebClient mClient;
		private final String mBaseUrl;

		public PercellomeSearch(SearchMode searchMode, Species species) {
			this(searchMode, species, new WebClient().connectTimeout(10_000).readTimeout(30_000), System.getProperty(URL_PROPERTY, DEFAULT_BASE_URL));
		}

		public PercellomeSearch(SearchMode searchMode, Species species, WebClient client, String baseUrl) {
			super(TITLE, columnsFor(searchMode));
			mSearchMode = searchMode;
			mSpecies = species;
			mClient = client;
			mBaseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
			setSearchSize(1);
			setThreadPoolSize(4);
		}

		public SearchMode getSearchMode() {
			return mSearchMode;
		}

		public Species getSpecies() {
			return mSpecies;
		}

		String psidUrl(String gene) {
			return mBaseUrl + "/psid/" + mSpecies.path() + "/" + WebClient.encode(gene);
		}

		String geneInfoUrl(String probe) {
			return mBaseUrl + "/geneinfo/" + mSpecies.path() + "/" + WebClient.encode(probe);
		}

		@Override
		public ArrayList<Object[]> getSearchResults(Object[] searchRequests) {
			ArrayList<Object[]> rows = new ArrayList<>();
			for (Object request : searchRequests) {
				if (request == null || request.toString().trim().isEmpty()) {
					continue;
				}
				String value = request.toString().trim();
				try {
					rows.addAll(mSearchMode == SearchMode.WITH_PROBE_IDS ? searchProbe(value) : searchGene(value));
				} catch (UnknownHostException e) {
					throw new IllegalStateException("Percellome cannot be reached (" + e.getMessage()
							+ "). The database has been offline since 2025 for a system update; see"
							+ " https://www.nihs.go.jp/tox/percellome.html", e);
				} catch (IOException | JSONException e) {
					throw new IllegalStateException("Percellome search for " + value + " failed: " + e.getMessage(), e);
				}
			}
			return rows;
		}

		List<Object[]> searchGene(String gene) throws IOException {
			WebClient.Response response = mClient.get(psidUrl(gene), "application/json");
			List<Object[]> rows = new ArrayList<>();
			if (response.isNotFound()) {
				return rows;
			}
			for (JSONObject record : records(response.requireOk())) {
				rows.add(new Object[] { gene, text(record, "id"), text(record, "Common") });
			}
			return rows;
		}

		List<Object[]> searchProbe(String probe) throws IOException {
			WebClient.Response response = mClient.get(geneInfoUrl(probe), "application/json");
			List<Object[]> rows = new ArrayList<>();
			if (response.isNotFound()) {
				return rows;
			}
			for (JSONObject record : records(response.requireOk())) {
				String[] go = parseDescription(firstText(record, "Descruption", "Description"));
				rows.add(new Object[] { probe, text(record, "Common"), go[0], go[1], go[2] });
			}
			return rows;
		}

		/**
		 * The records in a Percellome answer. The API returns a JSON array; RONE 1.x saw
		 * {@code [null]} for "nothing found" and records wrapped one level deeper. This accepts
		 * any nesting of arrays, objects, nulls, and strings that themselves contain JSON.
		 */
		static List<JSONObject> records(String body) {
			List<JSONObject> out = new ArrayList<>();
			String text = body == null ? "" : body.trim();
			if (text.isEmpty()) {
				return out;
			}
			if (!(text.startsWith("[") || text.startsWith("{") || text.equals("null"))) {
				throw new JSONException("Percellome did not answer with JSON: "
						+ (text.length() > 120 ? text.substring(0, 120) + "..." : text));
			}
			collect(new JSONTokener(text).nextValue(), out, 0);
			return out;
		}

		private static void collect(Object value, List<JSONObject> out, int depth) {
			if (depth > 5 || value == null || JSONObject.NULL.equals(value)) {
				return;
			}
			if (value instanceof JSONObject) {
				out.add((JSONObject) value);
			} else if (value instanceof JSONArray) {
				JSONArray array = (JSONArray) value;
				for (int i = 0; i < array.length(); i++) {
					collect(array.opt(i), out, depth + 1);
				}
			} else if (value instanceof String) {
				String s = ((String) value).trim();
				if (s.startsWith("{") || s.startsWith("[")) {
					collect(new JSONTokener(s).nextValue(), out, depth + 1);
				}
			}
		}

		private static String text(JSONObject record, String key) {
			return record.has(key) && !record.isNull(key) ? String.valueOf(record.get(key)).trim() : "";
		}

		private static String firstText(JSONObject record, String... keys) {
			for (String key : keys) {
				String value = text(record, key);
				if (!value.isEmpty()) {
					return value;
				}
			}
			return "";
		}

		private static final String BP = "<<<BiologicalProcess>>>";
		private static final String CC = "<<<CellularComponent>>>";
		private static final String MF = "<<<MolecularFunction>>>";

		/**
		 * Splits a Percellome description into GO biological process, cellular component
		 * and molecular function text. Sections may be missing or in any order; line breaks
		 * become spaces.
		 */
		public static String[] parseDescription(String description) {
			String text = description == null ? "" : description;
			return new String[] { section(text, BP), section(text, CC), section(text, MF) };
		}

		private static String section(String text, String marker) {
			int start = text.indexOf(marker);
			if (start < 0) {
				return "";
			}
			start += marker.length();
			int end = text.length();
			for (String other : new String[] { BP, CC, MF }) {
				int at = text.indexOf(other, start);
				if (at >= 0 && at < end) {
					end = at;
				}
			}
			return text.substring(start, end).replaceAll("\\s*[\\r\\n]+\\s*", " ").trim();
		}
	}
}
