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
import java.util.Collections;
import java.util.List;

import javax.swing.JMenu;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.pf4j.Extension;
import org.pf4j.PluginWrapper;

/**
 * Searches the InterMine data warehouses run by model-organism databases (HumanMine,
 * MouseMine, FlyMine, ...) through the InterMine REST API ({@code /service/query/results}).
 * Each mine gets a submenu with a pathway search and a GO annotation search.
 *
 * <p>Every mine answers the same PathQuery. A LOOKUP on Gene matches symbols, synonyms and
 * identifiers. AllianceMine holds several organisms, so its entries add a
 * {@code Gene.organism.name} constraint.
 */
public class InterMineSearchPlugin extends SearchPlugin {

	@SuppressWarnings("deprecation")
	public InterMineSearchPlugin(PluginWrapper wrapper) {
		super(wrapper);
	}

	/** One InterMine instance, or one organism of a multi-organism mine. */
	public static final class Mine {
		public final String id;
		public final String name;
		public final String serviceRoot;
		/**
		 * The full organism name to keep, such as "Rattus norvegicus", or {@code null} for a mine
		 * that holds one organism. Sent as a {@code Gene.organism.name} constraint.
		 */
		public final String organism;
		/** What the menu says about the organism. */
		public final String label;

		public Mine(String id, String name, String serviceRoot, String organism, String label) {
			this.id = id;
			this.name = name;
			this.serviceRoot = serviceRoot.endsWith("/") ? serviceRoot.substring(0, serviceRoot.length() - 1) : serviceRoot;
			this.organism = organism;
			this.label = label;
		}

		/** The service root, or the one given by system property {@code rone.intermine.<id>.url}. */
		public String root() {
			String override = System.getProperty("rone.intermine." + id + ".url");
			if (override == null || override.trim().isEmpty()) {
				return serviceRoot;
			}
			String o = override.trim();
			return o.endsWith("/") ? o.substring(0, o.length() - 1) : o;
		}

		@Override
		public String toString() {
			return name + " (" + label + ")";
		}
	}

	static final String ALLIANCE = "https://alliancemine.alliancegenome.org/alliancemine/service";

	/**
	 * The mines in the menu, each checked live on 2026-12-13 (doc/live-fixtures). RatMine and
	 * ZebrafishMine are gone; the Alliance of Genome Resources' AllianceMine holds rat and
	 * zebrafish genes (with human and frog), so those two come from AllianceMine with an organism
	 * constraint. TargetMine has its own plugin.
	 */
	public static final List<Mine> MINES = Collections.unmodifiableList(Arrays.asList(
			new Mine("humanmine", "HumanMine", "https://www.humanmine.org/humanmine/service", null, "human"),
			new Mine("mousemine", "MouseMine", "https://www.mousemine.org/mousemine/service", null, "mouse"),
			new Mine("alliancemine-rat", "AllianceMine", ALLIANCE, "Rattus norvegicus", "rat"),
			new Mine("alliancemine-zebrafish", "AllianceMine", ALLIANCE, "Danio rerio", "zebrafish"),
			new Mine("flymine", "FlyMine", "https://www.flymine.org/flymine/service", null, "fly"),
			new Mine("wormmine", "WormMine", "https://wormmine.alliancegenome.org/wormmine/service", null, "worm"),
			new Mine("yeastmine", "YeastMine", "https://yeastmine.alliancegenome.org/yeastmine/service", null, "yeast")));

	/** A query: a title, a view and its column names. */
	public enum Query {
		PATHWAYS("Pathways", new String[] { "Gene.primaryIdentifier", "Gene.symbol", "Gene.name", "Gene.organism.name",
				"Gene.pathways.identifier", "Gene.pathways.name" },
				new String[] { "Gene Primary Identifier", "Gene Symbol", "Name", "Organism", "Pathway Identifier",
						"Pathway Name" }),
		GO("GO Annotations", new String[] { "Gene.primaryIdentifier", "Gene.symbol", "Gene.organism.name",
				"Gene.goAnnotation.ontologyTerm.identifier", "Gene.goAnnotation.ontologyTerm.name",
				"Gene.goAnnotation.ontologyTerm.namespace", "Gene.goAnnotation.evidence.code.code" },
				new String[] { "Gene Primary Identifier", "Gene Symbol", "Organism", "GO Term", "GO Term Name",
						"Namespace", "Evidence Code" });

		final String label;
		final String[] view;
		final String[] columns;

		Query(String label, String[] view, String[] columns) {
			this.label = label;
			this.view = view;
			this.columns = columns;
		}

		public String label() {
			return label;
		}

		public String key() {
			return name().toLowerCase(java.util.Locale.ROOT);
		}
	}

	@Extension(ordinal = 2)
	public static class InterMineSearchExtension extends SearchExtension {
		@Override
		public JMenu getMenu() {
			JMenu menu = new JMenu("InterMine");
			menu.setName("plugin:intermine");
			for (Mine mine : MINES) {
				JMenu sub = new JMenu(mine.toString());
				sub.setName("plugin:intermine:" + mine.id);
				for (Query q : Query.values()) {
					sub.add(searchItem(q.label(), "plugin:intermine:" + mine.id + ":" + q.key(),
							() -> new InterMineSearch(mine, q)));
				}
				menu.add(sub);
			}
			return menu;
		}
	}

	public static class InterMineSearch extends Search {

		private final WebClient mClient;
		private final Mine mMine;
		private final Query mQuery;
		private final String mRoot;

		public InterMineSearch(Mine mine, Query query) {
			this(mine, query, new WebClient(), mine.root());
		}

		public InterMineSearch(Mine mine, Query query, WebClient client, String serviceRoot) {
			super(mine.name + (mine.organism == null ? "" : " " + mine.label) + " " + query.label(), query.columns);
			mMine = mine;
			mQuery = query;
			mClient = client;
			mRoot = serviceRoot.endsWith("/") ? serviceRoot.substring(0, serviceRoot.length() - 1) : serviceRoot;
			setSearchSize(1);
			setThreadPoolSize(2);
		}

		public Mine getMine() {
			return mMine;
		}

		public Query getQuery() {
			return mQuery;
		}

		static String queryXml(Query query, String gene, String organism) {
			return "<query model=\"genomic\" view=\"" + String.join(" ", query.view) + "\">"
					+ "<constraint path=\"Gene\" op=\"LOOKUP\" value=\"" + xmlEscape(gene) + "\"/>"
					+ (organism == null ? "" : "<constraint path=\"Gene.organism.name\" op=\"=\" value=\""
							+ xmlEscape(organism) + "\"/>")
					+ "</query>";
		}

		String url(String gene) {
			return mRoot + "/query/results?format=json&query=" + WebClient.encode(queryXml(mQuery, gene, mMine.organism));
		}

		static String xmlEscape(String text) {
			return text.replace("&", "&amp;").replace("\"", "&quot;").replace("<", "&lt;").replace(">", "&gt;");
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
					rows.addAll(parse(mQuery.columns.length, mClient.get(url(gene), "application/json").requireOk()));
				} catch (IOException | JSONException e) {
					throw new IllegalStateException(mMine.name + " search for " + gene + " failed: " + e.getMessage(), e);
				}
			}
			return rows;
		}

		/** InterMine reports query errors inside a 200 answer ({@code wasSuccessful=false}). */
		static List<Object[]> parse(int width, String json) {
			JSONObject root = new JSONObject(json);
			if (!root.optBoolean("wasSuccessful", true) || (root.has("error") && !root.isNull("error"))) {
				throw new JSONException("InterMine reported an error: " + root.opt("error"));
			}
			JSONArray results = root.optJSONArray("results");
			List<Object[]> rows = new ArrayList<>();
			for (int i = 0; results != null && i < results.length(); i++) {
				JSONArray cells = results.optJSONArray(i);
				if (cells == null) {
					continue;
				}
				Object[] row = new Object[width];
				for (int c = 0; c < width; c++) {
					row[c] = c < cells.length() && !cells.isNull(c) ? String.valueOf(cells.get(c)) : "";
				}
				rows.add(row);
			}
			return rows;
		}
	}
}
