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
import javax.swing.JMenuItem;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.pf4j.Extension;
import org.pf4j.PluginWrapper;

/**
 * Looks up the Reactome pathways each selected gene takes part in, using the Reactome
 * Analysis Service ({@code /AnalysisService/identifier/{id}}). One row per gene and pathway.
 */
public class ReactomeSearchPlugin extends SearchPlugin {

	@SuppressWarnings("deprecation")
	public ReactomeSearchPlugin(PluginWrapper wrapper) {
		super(wrapper);
	}

	@Extension(ordinal = 1)
	public static class ReactomeSearchExtension extends SearchExtension {

		@Override
		public JMenu getMenu() {
			JMenu menu = new JMenu("Reactome");
			menu.setName("plugin:reactome");
			JMenuItem geneSearch = new JMenuItem("with Gene Symbols");
			geneSearch.setName("plugin:reactome:genes");
			geneSearch.addActionListener(e -> {
				Selection selection = getCallback().getSelection();
				if (selection.isEmpty()) {
					return;
				}
				Search search = new ReactomeSearch();
				search.setUniqueSearchRequests(selection.toObjectArray());
				getCallback().startSearch(search);
			});
			menu.add(geneSearch);
			return menu;
		}
	}

	public static class ReactomeSearch extends Search {

		public static final String TITLE = "Reactome";
		public static final String DEFAULT_BASE_URL = "https://reactome.org/AnalysisService";
		/** System property that replaces {@link #DEFAULT_BASE_URL}, for a mirror or a local copy. */
		public static final String URL_PROPERTY = "rone.reactome.url";
		public static final int PAGE_SIZE = 500;
		/** Stop paging after this many pages per gene, as a safety net. */
		static final int MAX_PAGES = 50;

		public static final String[] COLUMNS = {
				"Gene Symbol",
				"Species Name",
				"Pathway Name",
				"Pathway stId",
				"Pathway Disease Association",
				"Lowest Level Pathway",
				"Entities Ratio",
				"Entities pValue",
				"Entities FDR" };

		private final WebClient mClient;
		private final String mBaseUrl;
		private int mPageSize = PAGE_SIZE;

		public ReactomeSearch() {
			this(new WebClient(), System.getProperty(URL_PROPERTY, DEFAULT_BASE_URL));
		}

		public ReactomeSearch(WebClient client, String baseUrl) {
			super(TITLE, COLUMNS);
			mClient = client;
			mBaseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
			setSearchSize(1);
			setThreadPoolSize(4);
		}

		/** Results per request; smaller values only make sense in tests. */
		ReactomeSearch pageSize(int pageSize) {
			mPageSize = Math.max(1, pageSize);
			return this;
		}

		static String url(String baseUrl, String gene, int pageSize, int page) {
			return baseUrl + "/identifier/" + WebClient.encode(gene)
					+ "?interactors=false&pageSize=" + pageSize + "&page=" + page
					+ "&sortBy=ENTITIES_PVALUE&order=ASC&resource=TOTAL&pValue=1&includeDisease=true";
		}

		@Override
		public ArrayList<Object[]> getSearchResults(Object[] searchRequests) {
			ArrayList<Object[]> rows = new ArrayList<>();
			for (Object request : searchRequests) {
				if (request == null || request.toString().trim().isEmpty()) {
					continue;
				}
				String gene = request.toString().trim();
				try {
					rows.addAll(search(gene));
				} catch (IOException | JSONException e) {
					throw new IllegalStateException("Reactome search for " + gene + " failed: " + e.getMessage(), e);
				}
			}
			return rows;
		}

		/** All pathways for one gene, following pages until every pathway has been read. */
		List<Object[]> search(String gene) throws IOException {
			List<Object[]> rows = new ArrayList<>();
			for (int page = 1; page <= MAX_PAGES; page++) {
				WebClient.Response response = mClient.get(url(mBaseUrl, gene, mPageSize, page), "application/json");
				if (response.isNotFound()) {
					return rows; // Reactome does not know this identifier
				}
				Page parsed = parse(gene, response.requireOk());
				rows.addAll(parsed.rows);
				if (parsed.rows.isEmpty() || page * mPageSize >= parsed.pathwaysFound) {
					break;
				}
			}
			return rows;
		}

		/** One page of an analysis result. */
		static final class Page {
			final int pathwaysFound;
			final List<Object[]> rows;

			Page(int pathwaysFound, List<Object[]> rows) {
				this.pathwaysFound = pathwaysFound;
				this.rows = rows;
			}
		}

		/** Turns an AnalysisService JSON answer into rows. Missing fields become "". */
		static Page parse(String gene, String json) {
			JSONObject root = new JSONObject(json);
			JSONArray pathways = root.optJSONArray("pathways");
			List<Object[]> rows = new ArrayList<>();
			if (pathways != null) {
				for (int i = 0; i < pathways.length(); i++) {
					JSONObject pathway = pathways.optJSONObject(i);
					if (pathway == null) {
						continue;
					}
					JSONObject species = pathway.optJSONObject("species");
					JSONObject entities = pathway.optJSONObject("entities");
					rows.add(new Object[] {
							gene,
							text(species, "name"),
							text(pathway, "name"),
							text(pathway, "stId"),
							text(pathway, "inDisease"),
							text(pathway, "llp"),
							text(entities, "ratio"),
							text(entities, "pValue"),
							text(entities, "fdr") });
				}
			}
			int found = root.optInt("pathwaysFound", rows.size());
			return new Page(found, rows);
		}

		private static String text(JSONObject object, String key) {
			if (object == null || !object.has(key) || object.isNull(key)) {
				return "";
			}
			return String.valueOf(object.get(key));
		}
	}
}
