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
 * Searches NCBI through E-utilities (eutils.ncbi.nlm.nih.gov):
 * <ul>
 * <li><b>Gene summaries</b>: the NCBI Gene record of each selected symbol (ID, name,
 *     location, aliases, RefSeq summary).</li>
 * <li><b>GEO data sets</b>: up to {@value GeoSearch#PER_GENE} GEO series (GSE) that mention each gene.</li>
 * </ul>
 * NCBI allows 3 requests a second without an API key, so RONE sends one request at a time
 * with a pause between them. Requests carry {@code tool=RONE} and no e-mail address.
 */
public class NcbiSearchPlugin extends SearchPlugin {

	@SuppressWarnings("deprecation")
	public NcbiSearchPlugin(PluginWrapper wrapper) {
		super(wrapper);
	}

	@Extension(ordinal = 7)
	public static class NcbiSearchExtension extends SearchExtension {
		@Override
		public JMenu getMenu() {
			JMenu menu = new JMenu("NCBI");
			menu.setName("plugin:ncbi");
			menu.add(speciesMenu("Gene Summaries", "plugin:ncbi:gene", GeneSearch::new, Species.values()));
			menu.add(speciesMenu("GEO Data Sets", "plugin:ncbi:geo", GeoSearch::new, Species.values()));
			return menu;
		}
	}

	abstract static class EutilsSearch extends Search {
		public static final String DEFAULT_BASE_URL = "https://eutils.ncbi.nlm.nih.gov/entrez/eutils";
		public static final String URL_PROPERTY = "rone.ncbi.url";
		public static final String TOOL = "RONE";
		/** Pause before each request, keeping under NCBI's 3 requests a second. */
		static final long PAUSE_MILLIS = 400;

		final WebClient mClient;
		final String mBaseUrl;
		final Species mSpecies;
		long mPauseMillis = PAUSE_MILLIS;

		EutilsSearch(String title, String[] columns, Species species, WebClient client, String baseUrl) {
			super(title, columns);
			mSpecies = species;
			mClient = client;
			mBaseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
			setSearchSize(1);
			setThreadPoolSize(1);
		}

		public Species getSpecies() {
			return mSpecies;
		}

		/** For tests: no pause. */
		EutilsSearch pause(long millis) {
			mPauseMillis = millis;
			return this;
		}

		String get(String url) throws IOException {
			if (mPauseMillis > 0) {
				try {
					Thread.sleep(mPauseMillis);
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
					throw new IOException("Interrupted", e);
				}
			}
			return mClient.get(url, "application/json").requireOk();
		}

		String esearch(String db, String term, int max) {
			return mBaseUrl + "/esearch.fcgi?db=" + db + "&term=" + WebClient.encode(term) + "&retmax=" + max
					+ "&retmode=json&tool=" + TOOL;
		}

		String esummary(String db, List<String> ids) {
			return mBaseUrl + "/esummary.fcgi?db=" + db + "&id=" + String.join(",", ids) + "&retmode=json&tool=" + TOOL;
		}

		/** The IDs from an esearch answer; an E-utilities error becomes an exception. */
		static List<String> ids(String json) {
			JSONObject o = new JSONObject(json);
			if (o.has("error")) {
				throw new JSONException("NCBI: " + o.get("error"));
			}
			JSONObject result = o.optJSONObject("esearchresult");
			List<String> ids = new ArrayList<>();
			if (result == null) {
				return ids;
			}
			if (result.has("ERROR")) {
				throw new JSONException("NCBI: " + result.get("ERROR"));
			}
			JSONArray list = result.optJSONArray("idlist");
			for (int i = 0; list != null && i < list.length(); i++) {
				ids.add(list.getString(i));
			}
			return ids;
		}

		/** The records of an esummary answer, in the order of its uids. */
		static List<JSONObject> records(String json) {
			JSONObject result = new JSONObject(json).optJSONObject("result");
			List<JSONObject> records = new ArrayList<>();
			if (result == null) {
				return records;
			}
			JSONArray uids = result.optJSONArray("uids");
			for (int i = 0; uids != null && i < uids.length(); i++) {
				JSONObject r = result.optJSONObject(uids.getString(i));
				if (r != null && !r.has("error")) {
					records.add(r);
				}
			}
			return records;
		}

		static String text(JSONObject o, String key) {
			Object v = o.opt(key);
			return v == null || v == JSONObject.NULL ? "" : v.toString();
		}

		@Override
		public ArrayList<Object[]> getSearchResults(Object[] genes) {
			ArrayList<Object[]> rows = new ArrayList<>();
			for (Object g : genes) {
				if (g == null || g.toString().trim().isEmpty()) {
					continue;
				}
				String gene = g.toString().trim();
				try {
					rows.addAll(search(gene));
				} catch (IOException | JSONException e) {
					throw new IllegalStateException(getTitle() + " search for " + gene + " failed: " + e.getMessage(), e);
				}
			}
			return rows;
		}

		abstract List<Object[]> search(String gene) throws IOException;

		/** Symbols are sent as a quoted phrase, so "HLA-A" is not split into two words. */
		static String symbol(String gene) {
			return "\"" + gene.replace("\"", "") + "\"";
		}
	}

	public static class GeneSearch extends EutilsSearch {
		public static final String TITLE = "NCBI Gene";
		public static final String[] COLUMNS = { "Gene Symbol", "NCBI Gene ID", "Official Symbol", "Name",
				"Chromosome", "Map Location", "Aliases", "Organism", "Summary" };

		public GeneSearch(Species species) {
			this(species, new WebClient(), System.getProperty(URL_PROPERTY, DEFAULT_BASE_URL));
		}

		public GeneSearch(Species species, WebClient client, String baseUrl) {
			super(TITLE, COLUMNS, species, client, baseUrl);
		}

		String term(String gene) {
			return symbol(gene) + "[sym] AND " + mSpecies.ncbiOrganism() + "[orgn] AND alive[prop]";
		}

		@Override
		List<Object[]> search(String gene) throws IOException {
			List<String> ids = ids(get(esearch("gene", term(gene), 5)));
			if (ids.isEmpty()) {
				return new ArrayList<>();
			}
			return parse(gene, get(esummary("gene", ids)));
		}

		static List<Object[]> parse(String gene, String json) {
			List<Object[]> rows = new ArrayList<>();
			for (JSONObject r : records(json)) {
				JSONObject organism = r.optJSONObject("organism");
				rows.add(new Object[] { gene, text(r, "uid"), text(r, "name"), text(r, "description"),
						text(r, "chromosome"), text(r, "maplocation"), text(r, "otheraliases"),
						organism == null ? "" : text(organism, "scientificname"), text(r, "summary") });
			}
			return rows;
		}
	}

	public static class GeoSearch extends EutilsSearch {
		public static final String TITLE = "GEO";
		public static final int PER_GENE = 20;
		public static final String[] COLUMNS = { "Gene Symbol", "GEO Accession", "Title", "Type", "Samples",
				"Platform", "Organism", "Published", "PubMed IDs", "Summary" };

		public GeoSearch(Species species) {
			this(species, new WebClient(), System.getProperty(URL_PROPERTY, DEFAULT_BASE_URL));
		}

		public GeoSearch(Species species, WebClient client, String baseUrl) {
			super(TITLE, COLUMNS, species, client, baseUrl);
		}

		String term(String gene) {
			return symbol(gene) + "[All Fields] AND \"" + mSpecies.scientificName() + "\"[Organism] AND gse[Entry Type]";
		}

		@Override
		List<Object[]> search(String gene) throws IOException {
			List<String> ids = ids(get(esearch("gds", term(gene), PER_GENE)));
			if (ids.isEmpty()) {
				return new ArrayList<>();
			}
			return parse(gene, get(esummary("gds", ids)));
		}

		static List<Object[]> parse(String gene, String json) {
			List<Object[]> rows = new ArrayList<>();
			for (JSONObject r : records(json)) {
				JSONArray pubmed = r.optJSONArray("pubmedids");
				List<String> ids = new ArrayList<>();
				for (int i = 0; pubmed != null && i < pubmed.length(); i++) {
					ids.add(pubmed.get(i).toString());
				}
				String gpl = text(r, "gpl");
				rows.add(new Object[] { gene, text(r, "accession"), text(r, "title"), text(r, "gdstype"),
						text(r, "n_samples"), gpl.isEmpty() ? "" : "GPL" + gpl.replace(";", "; GPL"), text(r, "taxon"),
						text(r, "pdat"), String.join(", ", ids), text(r, "summary") });
			}
			return rows;
		}
	}
}
