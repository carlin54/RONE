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
import java.util.List;

import javax.swing.JMenu;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.pf4j.Extension;
import org.pf4j.PluginWrapper;

/**
 * Searches STRING (string-db.org), the database of known and predicted protein-protein
 * interactions, through its REST API. Two searches:
 * <ul>
 * <li><b>Interaction partners</b>: the strongest partners of each selected gene.</li>
 * <li><b>Functional enrichment</b>: GO, KEGG, Reactome and other terms enriched in the whole selection.</li>
 * </ul>
 * STRING data is CC BY 4.0. STRING asks callers to identify themselves ({@code caller_identity})
 * and to wait a second between calls, so RONE sends one request at a time.
 */
public class StringSearchPlugin extends SearchPlugin {

	@SuppressWarnings("deprecation")
	public StringSearchPlugin(PluginWrapper wrapper) {
		super(wrapper);
	}

	@Extension(ordinal = 6)
	public static class StringSearchExtension extends SearchExtension {
		@Override
		public JMenu getMenu() {
			JMenu menu = new JMenu("STRING");
			menu.setName("plugin:string");
			menu.add(speciesMenu("Interaction Partners", "plugin:string:partners", StringPartnersSearch::new,
					Species.values()));
			menu.add(speciesMenu("Functional Enrichment of Selection", "plugin:string:enrichment",
					StringEnrichmentSearch::new, Species.values()));
			return menu;
		}
	}

	/** Shared by both STRING searches. */
	abstract static class StringSearch extends Search {
		public static final String DEFAULT_BASE_URL = "https://string-db.org";
		public static final String URL_PROPERTY = "rone.string.url";
		public static final String CALLER = "RONE_garuda_gadget";
		/** Larger than any selection, so the whole selection is sent in one request. */
		static final int WHOLE_SELECTION = 100_000;

		final WebClient mClient;
		final String mBaseUrl;
		final Species mSpecies;

		StringSearch(String title, String[] columns, Species species, WebClient client, String baseUrl) {
			super(title, columns);
			mSpecies = species;
			mClient = client;
			mBaseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
			setThreadPoolSize(1);
		}

		public Species getSpecies() {
			return mSpecies;
		}

		/** STRING separates identifiers with a carriage return (%0d). */
		static String identifiers(List<String> genes) {
			return WebClient.encode(String.join("\r", genes));
		}

		static List<String> genes(Object[] selection) {
			List<String> genes = new ArrayList<>();
			for (Object g : selection) {
				if (g != null && !g.toString().trim().isEmpty()) {
					genes.add(g.toString().trim());
				}
			}
			return genes;
		}

		/**
		 * STRING answers unknown identifiers with HTTP 400 and an error object, or an empty list.
		 * Both mean "nothing found" for RONE, as long as the message says the identifiers were not found.
		 */
		static boolean isNotFound(WebClient.Response r) {
			return (r.getStatus() == 400 || r.getStatus() == 404)
					&& r.getBody().toLowerCase(java.util.Locale.ROOT).contains("not found");
		}

		static String text(JSONObject o, String key) {
			Object v = o.opt(key);
			return v == null || v == JSONObject.NULL ? "" : v.toString();
		}

		static String join(JSONArray a) {
			if (a == null) {
				return "";
			}
			List<String> parts = new ArrayList<>();
			for (int i = 0; i < a.length(); i++) {
				parts.add(a.opt(i) == null ? "" : a.opt(i).toString());
			}
			return String.join(", ", parts);
		}
	}

	public static class StringPartnersSearch extends StringSearch {
		public static final String TITLE = "STRING partners";
		public static final int PARTNERS_PER_GENE = 10;
		public static final String[] COLUMNS = { "Gene Symbol", "Partner", "Combined Score", "Experimental",
				"Database", "Text Mining", "Co-expression", "Neighbourhood", "Gene Fusion", "Co-occurrence",
				"STRING ID", "Partner STRING ID" };

		public StringPartnersSearch(Species species) {
			this(species, new WebClient(), System.getProperty(URL_PROPERTY, DEFAULT_BASE_URL));
		}

		public StringPartnersSearch(Species species, WebClient client, String baseUrl) {
			super(TITLE, COLUMNS, species, client, baseUrl);
			setSearchSize(50);
		}

		String url(List<String> genes) {
			return mBaseUrl + "/api/json/interaction_partners?identifiers=" + identifiers(genes) + "&species="
					+ mSpecies.taxonId() + "&limit=" + PARTNERS_PER_GENE + "&caller_identity=" + CALLER;
		}

		@Override
		public ArrayList<Object[]> getSearchResults(Object[] selection) {
			List<String> genes = genes(selection);
			if (genes.isEmpty()) {
				return new ArrayList<>();
			}
			try {
				WebClient.Response r = mClient.get(url(genes), "application/json");
				if (isNotFound(r)) {
					return new ArrayList<>();
				}
				return parse(r.requireOk());
			} catch (IOException | JSONException e) {
				throw new IllegalStateException("STRING partner search failed: " + e.getMessage(), e);
			}
		}

		static ArrayList<Object[]> parse(String json) {
			ArrayList<Object[]> rows = new ArrayList<>();
			String trimmed = json.trim();
			if (trimmed.startsWith("{")) {
				throw new JSONException("STRING error: " + new JSONObject(trimmed).optString("Error", trimmed));
			}
			JSONArray a = new JSONArray(trimmed);
			for (int i = 0; i < a.length(); i++) {
				JSONObject o = a.getJSONObject(i);
				rows.add(new Object[] { text(o, "preferredName_A"), text(o, "preferredName_B"), text(o, "score"),
						text(o, "escore"), text(o, "dscore"), text(o, "tscore"), text(o, "ascore"), text(o, "nscore"),
						text(o, "fscore"), text(o, "pscore"), text(o, "stringId_A"), text(o, "stringId_B") });
			}
			return rows;
		}
	}

	public static class StringEnrichmentSearch extends StringSearch {
		public static final String TITLE = "STRING enrichment";
		public static final String[] COLUMNS = { "Category", "Term", "Description", "Genes in Term (selection)",
				"Genes in Term (background)", "p-value", "FDR", "Genes" };

		public StringEnrichmentSearch(Species species) {
			this(species, new WebClient(), System.getProperty(URL_PROPERTY, DEFAULT_BASE_URL));
		}

		public StringEnrichmentSearch(Species species, WebClient client, String baseUrl) {
			super(TITLE, COLUMNS, species, client, baseUrl);
			// Enrichment is about the selection as a whole, so it goes in one request.
			setSearchSize(WHOLE_SELECTION);
		}

		String url(List<String> genes) {
			return mBaseUrl + "/api/json/enrichment?identifiers=" + identifiers(genes) + "&species="
					+ mSpecies.taxonId() + "&caller_identity=" + CALLER;
		}

		@Override
		public ArrayList<Object[]> getSearchResults(Object[] selection) {
			List<String> genes = genes(selection);
			if (genes.isEmpty()) {
				return new ArrayList<>();
			}
			try {
				WebClient.Response r = mClient.get(url(genes), "application/json");
				if (isNotFound(r)) {
					return new ArrayList<>();
				}
				return parse(r.requireOk());
			} catch (IOException | JSONException e) {
				throw new IllegalStateException("STRING enrichment failed: " + e.getMessage(), e);
			}
		}

		static ArrayList<Object[]> parse(String json) {
			ArrayList<Object[]> rows = new ArrayList<>();
			String trimmed = json.trim();
			if (trimmed.startsWith("{")) {
				throw new JSONException("STRING error: " + new JSONObject(trimmed).optString("Error", trimmed));
			}
			JSONArray a = new JSONArray(trimmed);
			for (int i = 0; i < a.length(); i++) {
				JSONObject o = a.getJSONObject(i);
				rows.add(new Object[] { text(o, "category"), text(o, "term"), text(o, "description"),
						text(o, "number_of_genes"), text(o, "number_of_genes_in_background"), text(o, "p_value"),
						text(o, "fdr"), join(o.optJSONArray("preferredNames")) });
			}
			return rows;
		}
	}
}
