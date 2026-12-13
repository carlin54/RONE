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
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import javax.swing.JMenu;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.pf4j.Extension;
import org.pf4j.PluginWrapper;

/**
 * Looks up Ensembl genes for the selected gene symbols, through the Ensembl REST API
 * ({@code rest.ensembl.org}). Symbols are sent in batches of up to 1000 with
 * {@code POST /lookup/symbol/:species}, which Ensembl answers with one record per symbol found.
 * Ensembl asks clients to stay under 15 requests a second; RONE sends one batch at a time.
 */
public class EnsemblSearchPlugin extends SearchPlugin {

	@SuppressWarnings("deprecation")
	public EnsemblSearchPlugin(PluginWrapper wrapper) {
		super(wrapper);
	}

	@Extension(ordinal = 3)
	public static class EnsemblSearchExtension extends SearchExtension {
		@Override
		public JMenu getMenu() {
			JMenu menu = new JMenu("Ensembl");
			menu.setName("plugin:ensembl");
			menu.add(speciesMenu("Gene IDs and Locations", "plugin:ensembl:genes", EnsemblSearch::new, Species.values()));
			return menu;
		}
	}

	public static class EnsemblSearch extends Search {

		public static final String TITLE = "Ensembl";
		public static final String DEFAULT_BASE_URL = "https://rest.ensembl.org";
		public static final String URL_PROPERTY = "rone.ensembl.url";
		/** Ensembl's limit for one POST /lookup/symbol request. */
		public static final int BATCH_SIZE = 1000;

		public static final String[] COLUMNS = { "Gene Symbol", "Ensembl Gene ID", "Name", "Biotype", "Description",
				"Chromosome", "Start", "End", "Strand", "Assembly", "Species" };

		private final WebClient mClient;
		private final String mBaseUrl;
		private final Species mSpecies;

		public EnsemblSearch(Species species) {
			this(species, new WebClient(), System.getProperty(URL_PROPERTY, DEFAULT_BASE_URL));
		}

		public EnsemblSearch(Species species, WebClient client, String baseUrl) {
			super(TITLE, COLUMNS);
			mSpecies = species;
			mClient = client;
			mBaseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
			setSearchSize(BATCH_SIZE);
			setThreadPoolSize(1);
		}

		public Species getSpecies() {
			return mSpecies;
		}

		String url() {
			return mBaseUrl + "/lookup/symbol/" + mSpecies.ensemblName();
		}

		static String body(List<String> symbols) {
			return new JSONObject().put("symbols", new JSONArray(symbols)).toString();
		}

		@Override
		public ArrayList<Object[]> getSearchResults(Object[] genes) {
			List<String> symbols = new ArrayList<>();
			for (Object g : genes) {
				if (g != null && !g.toString().trim().isEmpty()) {
					symbols.add(g.toString().trim());
				}
			}
			if (symbols.isEmpty()) {
				return new ArrayList<>();
			}
			try {
				String json = mClient.post(url(), "application/json", body(symbols), "application/json").requireOk();
				return parse(symbols, json);
			} catch (IOException | JSONException e) {
				throw new IllegalStateException("Ensembl search for " + symbols.size() + " gene(s) failed: "
						+ e.getMessage(), e);
			}
		}

		/**
		 * Turns Ensembl's answer (an object keyed by the symbols it found) into rows, in the order
		 * the symbols were asked for. Symbols Ensembl does not know are left out.
		 */
		static ArrayList<Object[]> parse(List<String> asked, String json) {
			JSONObject answer = new JSONObject(json);
			ArrayList<Object[]> rows = new ArrayList<>();
			List<String> done = new ArrayList<>();
			for (String symbol : asked) {
				JSONObject gene = answer.optJSONObject(symbol);
				if (gene == null) {
					// Ensembl may change the case of a key; fall back to a case-insensitive match.
					for (String key : answer.keySet()) {
						if (key.equalsIgnoreCase(symbol) && !done.contains(key)) {
							gene = answer.optJSONObject(key);
							break;
						}
					}
				}
				if (gene == null) {
					continue;
				}
				done.add(symbol);
				rows.add(new Object[] { symbol, text(gene, "id"), text(gene, "display_name"), text(gene, "biotype"),
						description(text(gene, "description")), text(gene, "seq_region_name"), text(gene, "start"),
						text(gene, "end"), strand(gene.opt("strand")), text(gene, "assembly_name"), text(gene, "species") });
			}
			return rows;
		}

		/** Removes the "[Source:HGNC Symbol;Acc:HGNC:11998]" tail Ensembl adds to descriptions. */
		static String description(String d) {
			return d.replaceAll("\\s*\\[Source:[^\\]]*\\]\\s*$", "");
		}

		static String strand(Object s) {
			if (s instanceof Number) {
				int v = ((Number) s).intValue();
				return v > 0 ? "+" : v < 0 ? "-" : "";
			}
			return s == null || s == JSONObject.NULL ? "" : s.toString();
		}

		static String text(JSONObject o, String key) {
			Object v = o.opt(key);
			return v == null || v == JSONObject.NULL ? "" : v.toString();
		}

		static List<String> columns() {
			return Arrays.asList(COLUMNS);
		}
	}
}
