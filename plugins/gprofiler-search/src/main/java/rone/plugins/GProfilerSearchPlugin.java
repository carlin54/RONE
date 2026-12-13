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
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.swing.JMenu;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.pf4j.Extension;
import org.pf4j.PluginWrapper;

/**
 * Analyses the selected genes as one list with g:Profiler (biit.cs.ut.ee/gprofiler):
 * <ul>
 * <li><b>Functional enrichment</b> ({@code g:GOSt}): GO, KEGG, Reactome, WikiPathways,
 *     TRANSFAC, miRTarBase, Human Protein Atlas, CORUM and HPO terms enriched in the list,
 *     with g:Profiler's multiple-testing correction (g:SCS, adjusted p &lt; 0.05).</li>
 * <li><b>Convert to Ensembl IDs</b> ({@code g:Convert}).</li>
 * </ul>
 * Both send the whole selection in one POST request.
 */
public class GProfilerSearchPlugin extends SearchPlugin {

	@SuppressWarnings("deprecation")
	public GProfilerSearchPlugin(PluginWrapper wrapper) {
		super(wrapper);
	}

	@Extension(ordinal = 5)
	public static class GProfilerSearchExtension extends SearchExtension {
		@Override
		public JMenu getMenu() {
			JMenu menu = new JMenu("g:Profiler");
			menu.setName("plugin:gprofiler");
			menu.add(speciesMenu("Functional Enrichment of Selection", "plugin:gprofiler:gost", GostSearch::new,
					Species.values()));
			menu.add(speciesMenu("Convert to Ensembl IDs", "plugin:gprofiler:convert", ConvertSearch::new,
					Species.values()));
			return menu;
		}
	}

	abstract static class GProfilerSearch extends Search {
		public static final String DEFAULT_BASE_URL = "https://biit.cs.ut.ee/gprofiler";
		public static final String URL_PROPERTY = "rone.gprofiler.url";
		static final int WHOLE_SELECTION = 100_000;

		final WebClient mClient;
		final String mBaseUrl;
		final Species mSpecies;

		GProfilerSearch(String title, String[] columns, Species species, WebClient client, String baseUrl) {
			super(title, columns);
			mSpecies = species;
			mClient = client;
			mBaseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
			setSearchSize(WHOLE_SELECTION);
			setThreadPoolSize(1);
		}

		public Species getSpecies() {
			return mSpecies;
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

		static String text(JSONObject o, String key) {
			Object v = o.opt(key);
			return v == null || v == JSONObject.NULL ? "" : v.toString();
		}

		/** g:Profiler reports bad requests as {"message": "..."} with a 4xx status. */
		static String errorOf(WebClient.Response r) {
			try {
				return new JSONObject(r.getBody()).optString("message", r.getBody());
			} catch (JSONException e) {
				return r.getBody();
			}
		}
	}

	public static class GostSearch extends GProfilerSearch {
		public static final String TITLE = "g:Profiler enrichment";
		public static final String[] COLUMNS = { "Source", "Term ID", "Term Name", "Adjusted p-value",
				"Term Size", "Query Size", "Intersection Size", "Precision", "Recall", "Genes" };

		public GostSearch(Species species) {
			this(species, new WebClient().readTimeout(120_000), System.getProperty(URL_PROPERTY, DEFAULT_BASE_URL));
		}

		public GostSearch(Species species, WebClient client, String baseUrl) {
			super(TITLE, COLUMNS, species, client, baseUrl);
		}

		String url() {
			return mBaseUrl + "/api/gost/profile/";
		}

		static String body(Species species, List<String> genes) {
			return new JSONObject().put("organism", species.gProfilerName()).put("query", new JSONArray(genes))
					.put("user_threshold", 0.05).put("all_results", false).put("ordered", false)
					.put("no_evidences", false).toString();
		}

		@Override
		public ArrayList<Object[]> getSearchResults(Object[] selection) {
			List<String> genes = genes(selection);
			if (genes.isEmpty()) {
				return new ArrayList<>();
			}
			try {
				WebClient.Response r = mClient.post(url(), "application/json", body(mSpecies, genes), "application/json");
				if (!r.isOk()) {
					throw new IOException("HTTP " + r.getStatus() + ": " + errorOf(r));
				}
				return parse(r.getBody());
			} catch (IOException | JSONException e) {
				throw new IllegalStateException("g:Profiler enrichment failed: " + e.getMessage(), e);
			}
		}

		/**
		 * Turns a g:GOSt answer into rows. The genes in each term come from {@code intersections},
		 * which lists evidence per query gene in the order of {@code meta.genes_metadata.query.*.ensgs};
		 * those Ensembl IDs are mapped back to the symbols the user selected.
		 */
		static ArrayList<Object[]> parse(String json) {
			JSONObject answer = new JSONObject(json);
			JSONArray result = answer.optJSONArray("result");
			ArrayList<Object[]> rows = new ArrayList<>();
			if (result == null) {
				return rows;
			}
			List<String> ensgs = new ArrayList<>();
			Map<String, String> symbolOf = new HashMap<>();
			JSONObject query = answer.optJSONObject("meta") == null ? null
					: answer.getJSONObject("meta").optJSONObject("genes_metadata") == null ? null
							: answer.getJSONObject("meta").getJSONObject("genes_metadata").optJSONObject("query");
			if (query != null && !query.isEmpty()) {
				JSONObject q = query.getJSONObject(query.keys().next());
				JSONArray ids = q.optJSONArray("ensgs");
				for (int i = 0; ids != null && i < ids.length(); i++) {
					ensgs.add(ids.getString(i));
				}
				JSONObject mapping = q.optJSONObject("mapping");
				if (mapping != null) {
					for (String symbol : mapping.keySet()) {
						JSONArray mapped = mapping.optJSONArray(symbol);
						for (int i = 0; mapped != null && i < mapped.length(); i++) {
							symbolOf.putIfAbsent(mapped.getString(i), symbol);
						}
					}
				}
			}
			for (int i = 0; i < result.length(); i++) {
				JSONObject t = result.getJSONObject(i);
				Set<String> genes = new LinkedHashSet<>();
				JSONArray inter = t.optJSONArray("intersections");
				for (int g = 0; inter != null && g < inter.length() && g < ensgs.size(); g++) {
					JSONArray evidence = inter.optJSONArray(g);
					if (evidence != null && evidence.length() > 0) {
						String id = ensgs.get(g);
						genes.add(symbolOf.getOrDefault(id, id));
					}
				}
				rows.add(new Object[] { text(t, "source"), text(t, "native"), text(t, "name"), text(t, "p_value"),
						text(t, "term_size"), text(t, "query_size"), text(t, "intersection_size"), text(t, "precision"),
						text(t, "recall"), String.join(", ", genes) });
			}
			return rows;
		}
	}

	public static class ConvertSearch extends GProfilerSearch {
		public static final String TITLE = "g:Profiler IDs";
		public static final String[] COLUMNS = { "Gene Symbol", "Ensembl Gene ID", "Name", "Description",
				"Namespaces" };

		public ConvertSearch(Species species) {
			this(species, new WebClient(), System.getProperty(URL_PROPERTY, DEFAULT_BASE_URL));
		}

		public ConvertSearch(Species species, WebClient client, String baseUrl) {
			super(TITLE, COLUMNS, species, client, baseUrl);
		}

		String url() {
			return mBaseUrl + "/api/convert/convert/";
		}

		static String body(Species species, List<String> genes) {
			return new JSONObject().put("organism", species.gProfilerName()).put("target", "ENSG")
					.put("query", new JSONArray(genes)).toString();
		}

		@Override
		public ArrayList<Object[]> getSearchResults(Object[] selection) {
			List<String> genes = genes(selection);
			if (genes.isEmpty()) {
				return new ArrayList<>();
			}
			try {
				WebClient.Response r = mClient.post(url(), "application/json", body(mSpecies, genes), "application/json");
				if (!r.isOk()) {
					throw new IOException("HTTP " + r.getStatus() + ": " + errorOf(r));
				}
				return parse(r.getBody());
			} catch (IOException | JSONException e) {
				throw new IllegalStateException("g:Profiler conversion failed: " + e.getMessage(), e);
			}
		}

		/** One row per conversion; genes g:Profiler cannot convert ("None") are left out. */
		static ArrayList<Object[]> parse(String json) {
			JSONArray result = new JSONObject(json).optJSONArray("result");
			ArrayList<Object[]> rows = new ArrayList<>();
			for (int i = 0; result != null && i < result.length(); i++) {
				JSONObject c = result.getJSONObject(i);
				String converted = text(c, "converted");
				if (converted.isEmpty() || "None".equals(converted)) {
					continue;
				}
				rows.add(new Object[] { text(c, "incoming"), converted, text(c, "name"),
						text(c, "description").replaceAll("\\s*\\[Source:[^\\]]*\\]\\s*$", ""),
						text(c, "namespaces") });
			}
			return rows;
		}
	}
}
