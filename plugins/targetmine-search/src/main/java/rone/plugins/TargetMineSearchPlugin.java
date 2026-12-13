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
 * Looks up the pathways of each selected gene in TargetMine, an InterMine data warehouse
 * for drug target discovery. Uses the InterMine REST API ({@code /service/query/results})
 * directly, so the plugin needs no client libraries.
 *
 * <p>Any InterMine (HumanMine, MouseMine, FlyMine, ...) with a {@code Gene.pathways}
 * collection answers the same query; {@link TargetMineSearch#TargetMineSearch(WebClient, String)}
 * takes the service root.
 */
public class TargetMineSearchPlugin extends SearchPlugin {

	@SuppressWarnings("deprecation")
	public TargetMineSearchPlugin(PluginWrapper wrapper) {
		super(wrapper);
	}

	@Extension(ordinal = 1)
	public static class TargetMineSearchExtension extends SearchExtension {

		@Override
		public JMenu getMenu() {
			JMenu menu = new JMenu("TargetMine");
			menu.setName("plugin:targetmine");
			// TargetMine's LOOKUP matches a symbol in every organism it holds (human, mouse,
			// rat), so TP53 also returns rat Tp53. The first item keeps human genes only.
			menu.add(item("with Human Gene Symbols", "plugin:targetmine:human", TargetMineSearch.HUMAN));
			menu.add(item("with Gene Symbols (all organisms)", "plugin:targetmine:genes", null));
			return menu;
		}

		private JMenuItem item(String text, String name, String organism) {
			JMenuItem item = new JMenuItem(text);
			item.setName(name);
			item.addActionListener(e -> {
				Selection selection = getCallback().getSelection();
				if (selection.isEmpty()) {
					return;
				}
				Search search = new TargetMineSearch().organism(organism);
				search.setUniqueSearchRequests(selection.toObjectArray());
				getCallback().startSearch(search);
			});
			return item;
		}
	}

	public static class TargetMineSearch extends Search {

		public static final String TITLE = "TargetMine";
		public static final String DEFAULT_SERVICE_ROOT = "https://targetmine.mizuguchilab.org/targetmine/service";
		/** System property that replaces {@link #DEFAULT_SERVICE_ROOT}, for a mirror or a local copy. */
		public static final String URL_PROPERTY = "rone.targetmine.url";

		/** The query's view, in column order. */
		static final String[] VIEW = {
				"Gene.primaryIdentifier",
				"Gene.symbol",
				"Gene.name",
				"Gene.pathways.identifier",
				"Gene.pathways.name",
				"Gene.pathways.organism.name",
				"Gene.pathways.label1",
				"Gene.pathways.label2" };

		public static final String[] COLUMNS = {
				"Gene Primary Identifier",
				"Gene Symbol",
				"Name",
				"Pathways Identifier",
				"Pathways Name",
				"Organism Name",
				"Gene Pathways Label 1",
				"Gene Pathways Label 2" };

		/**
		 * The LOOKUP organism for human genes. TargetMine wants the short name: checked live on
		 * 2026-12-13, "H. sapiens" gave 189 human rows for TP53 while "Homo sapiens" gave none.
		 */
		public static final String HUMAN = "H. sapiens";

		private final WebClient mClient;
		private final String mServiceRoot;
		private String mOrganism;

		public TargetMineSearch() {
			this(new WebClient(), System.getProperty(URL_PROPERTY, DEFAULT_SERVICE_ROOT));
		}

		public TargetMineSearch(WebClient client, String serviceRoot) {
			super(TITLE, COLUMNS);
			mClient = client;
			mServiceRoot = serviceRoot.endsWith("/") ? serviceRoot.substring(0, serviceRoot.length() - 1) : serviceRoot;
			setSearchSize(1);
			setThreadPoolSize(4);
		}

		/** Limits the LOOKUP to one organism, such as {@link #HUMAN}; {@code null} means every organism. */
		public TargetMineSearch organism(String organism) {
			mOrganism = organism == null || organism.trim().isEmpty() ? null : organism.trim();
			return this;
		}

		public String getOrganism() {
			return mOrganism;
		}

		/** The PathQuery XML for one gene in every organism. */
		static String queryXml(String gene) {
			return queryXml(gene, null);
		}

		/** The PathQuery XML for one gene: a LOOKUP on Gene, which matches symbols and identifiers. */
		static String queryXml(String gene, String organism) {
			return "<query model=\"genomic\" view=\"" + String.join(" ", VIEW) + "\""
					+ " sortOrder=\"Gene.primaryIdentifier ASC\">"
					+ "<constraint path=\"Gene\" op=\"LOOKUP\" value=\"" + xmlEscape(gene) + "\""
					+ (organism == null ? "" : " extraValue=\"" + xmlEscape(organism) + "\"")
					+ "/></query>";
		}

		static String url(String serviceRoot, String gene) {
			return url(serviceRoot, gene, null);
		}

		static String url(String serviceRoot, String gene, String organism) {
			return serviceRoot + "/query/results?format=json&query=" + WebClient.encode(queryXml(gene, organism));
		}

		static String xmlEscape(String text) {
			return text.replace("&", "&amp;").replace("\"", "&quot;").replace("<", "&lt;").replace(">", "&gt;");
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
					WebClient.Response response = mClient.get(url(mServiceRoot, gene, mOrganism), "application/json");
					rows.addAll(parse(response.requireOk()));
				} catch (IOException | JSONException e) {
					throw new IllegalStateException("TargetMine search for " + gene + " failed: " + e.getMessage(), e);
				}
			}
			return rows;
		}

		/**
		 * Turns an InterMine JSON result into rows. InterMine reports query errors inside a
		 * 200 answer ({@code wasSuccessful=false}), so those are raised as exceptions.
		 */
		static List<Object[]> parse(String json) {
			JSONObject root = new JSONObject(json);
			if (!root.optBoolean("wasSuccessful", true) || (root.has("error") && !root.isNull("error"))) {
				throw new JSONException("TargetMine reported an error: " + root.opt("error"));
			}
			JSONArray results = root.optJSONArray("results");
			List<Object[]> rows = new ArrayList<>();
			if (results == null) {
				return rows;
			}
			for (int i = 0; i < results.length(); i++) {
				JSONArray cells = results.optJSONArray(i);
				if (cells == null) {
					continue;
				}
				Object[] row = new Object[COLUMNS.length];
				for (int c = 0; c < row.length; c++) {
					row[c] = c < cells.length() && !cells.isNull(c) ? String.valueOf(cells.get(c)) : "";
				}
				rows.add(row);
			}
			return rows;
		}
	}
}
