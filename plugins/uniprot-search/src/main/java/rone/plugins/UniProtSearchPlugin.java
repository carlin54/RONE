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
import java.util.List;
import java.util.Map;

import javax.swing.JMenu;

import org.pf4j.Extension;
import org.pf4j.PluginWrapper;

/**
 * Looks up reviewed (Swiss-Prot) UniProtKB entries for each selected gene symbol, or the
 * unreviewed (TrEMBL) entries when a gene has no reviewed one, through the
 * UniProt REST API ({@code rest.uniprot.org/uniprotkb/search}), asking for tab-separated text.
 * UniProt data is CC BY 4.0.
 */
public class UniProtSearchPlugin extends SearchPlugin {

	@SuppressWarnings("deprecation")
	public UniProtSearchPlugin(PluginWrapper wrapper) {
		super(wrapper);
	}

	@Extension(ordinal = 5)
	public static class UniProtSearchExtension extends SearchExtension {
		@Override
		public JMenu getMenu() {
			JMenu menu = new JMenu("UniProt");
			menu.setName("plugin:uniprot");
			menu.add(speciesMenu("Proteins for Gene Symbols", "plugin:uniprot:proteins", UniProtSearch::new,
					Species.values()));
			return menu;
		}
	}

	public static class UniProtSearch extends Search {

		public static final String TITLE = "UniProt";
		public static final String DEFAULT_BASE_URL = "https://rest.uniprot.org";
		public static final String URL_PROPERTY = "rone.uniprot.url";

		/** UniProt's return fields, in column order. */
		static final String[] FIELDS = { "accession", "id", "gene_primary", "protein_name", "organism_name", "length",
				"cc_function", "cc_subcellular_location", "cc_disease" };

		/** The TSV header UniProt gives each field. */
		static final String[] HEADERS = { "Entry", "Entry Name", "Gene Names (primary)", "Protein names", "Organism",
				"Length", "Function [CC]", "Subcellular location [CC]", "Involvement in disease" };

		public static final String[] COLUMNS = { "Gene Symbol", "UniProt Accession", "Entry Name", "Primary Gene",
				"Protein Name", "Organism", "Length", "Function", "Subcellular Location", "Disease", "Review Status" };

		public static final String REVIEWED = "Swiss-Prot (reviewed)";
		public static final String UNREVIEWED = "TrEMBL (unreviewed)";

		private final WebClient mClient;
		private final String mBaseUrl;
		private final Species mSpecies;

		public UniProtSearch(Species species) {
			this(species, new WebClient(), System.getProperty(URL_PROPERTY, DEFAULT_BASE_URL));
		}

		public UniProtSearch(Species species, WebClient client, String baseUrl) {
			super(TITLE, COLUMNS);
			mSpecies = species;
			mClient = client;
			mBaseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
			setSearchSize(1);
			setThreadPoolSize(3);
		}

		public Species getSpecies() {
			return mSpecies;
		}

		static String query(String gene, Species species) {
			return query(gene, species, true);
		}

		static String query(String gene, Species species, boolean reviewed) {
			return "(gene_exact:" + quote(gene) + ") AND (organism_id:" + species.taxonId() + ")"
					+ (reviewed ? " AND (reviewed:true)" : "");
		}

		/** Quotes a symbol that contains anything but letters, digits, '-', '_' or '.'. */
		static String quote(String gene) {
			return gene.matches("[A-Za-z0-9._-]+") ? gene : "\"" + gene.replace("\"", "") + "\"";
		}

		String url(String gene) {
			return url(gene, true);
		}

		String url(String gene, boolean reviewed) {
			return mBaseUrl + "/uniprotkb/search?query=" + WebClient.encode(query(gene, mSpecies, reviewed)) + "&fields="
					+ String.join(",", FIELDS) + "&format=tsv&size=25";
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
					List<Object[]> found = parse(gene, mClient.get(url(gene, true), "text/plain").requireOk());
					if (found.isEmpty()) {
						// Some genes (rat Egfr, for one) have only unreviewed TrEMBL entries.
						found = parse(gene, mClient.get(url(gene, false), "text/plain").requireOk(), UNREVIEWED);
					}
					rows.addAll(found);
				} catch (IOException e) {
					throw new IllegalStateException("UniProt search for " + gene + " failed: " + e.getMessage(), e);
				}
			}
			return rows;
		}

		/**
		 * Turns UniProt TSV into rows, finding columns by their header so a reordering does not
		 * shift values. The "FUNCTION: " style prefixes UniProt puts on comment fields are removed.
		 */
		static List<Object[]> parse(String gene, String tsv) {
			return parse(gene, tsv, REVIEWED);
		}

		static List<Object[]> parse(String gene, String tsv, String status) {
			List<Object[]> rows = new ArrayList<>();
			String[] lines = tsv.replace("\r", "").split("\n");
			if (lines.length == 0 || lines[0].trim().isEmpty()) {
				return rows;
			}
			String[] header = lines[0].split("\t", -1);
			Map<String, Integer> index = new HashMap<>();
			for (int i = 0; i < header.length; i++) {
				index.put(header[i].trim(), i);
			}
			if (!index.containsKey("Entry")) {
				throw new IllegalStateException("UniProt answered without an Entry column: " + abbreviate(lines[0]));
			}
			for (int l = 1; l < lines.length; l++) {
				if (lines[l].trim().isEmpty()) {
					continue;
				}
				String[] cells = lines[l].split("\t", -1);
				Object[] row = new Object[COLUMNS.length];
				row[0] = gene;
				for (int f = 0; f < HEADERS.length; f++) {
					Integer at = index.get(HEADERS[f]);
					String value = at == null || at >= cells.length ? "" : cells[at];
					row[f + 1] = clean(value);
				}
				row[COLUMNS.length - 1] = status;
				rows.add(row);
			}
			return rows;
		}

		static String clean(String value) {
			String v = value.trim();
			for (String prefix : new String[] { "FUNCTION: ", "SUBCELLULAR LOCATION: ", "DISEASE: " }) {
				v = v.replace(prefix, "");
			}
			// Drop the evidence tags, e.g. {ECO:0000269|PubMed:12345}, which make cells unreadable.
			return v.replaceAll("\\s*\\{ECO:[^}]*\\}", "").trim();
		}

		private static String abbreviate(String s) {
			return s.length() > 120 ? s.substring(0, 120) + "..." : s;
		}
	}
}
