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

import java.util.function.Supplier;

import javax.swing.JMenu;
import javax.swing.JMenuItem;

import org.pf4j.ExtensionPoint;

/**
 * The extension point RONE plugins implement. RONE adds the menu returned by
 * {@link #getMenu()} under its Plugins menu. When the user picks a menu item, the plugin
 * reads the selected cells with {@code getCallback().getSelection()}, builds a
 * {@link Search}, and starts it with {@code getCallback().startSearch(search)}. RONE runs
 * the search in the background and shows the results in a new tab.
 */
public abstract class SearchExtension implements ExtensionPoint {

	private SearchCallback mSearchCallback;

	/** The plugin's menu, or {@code null} to add nothing. */
	public abstract JMenu getMenu();

	/** Called by RONE before {@link #getMenu()}. */
	public final void setSearchCallback(SearchCallback searchCallback) {
		mSearchCallback = searchCallback;
	}

	public final SearchCallback getCallback() {
		return mSearchCallback;
	}

	/**
	 * A menu item that runs a search on the selected cells: when clicked it takes the selection,
	 * asks {@code factory} for a new {@link Search}, gives it the unique selected values and starts it.
	 * Does nothing when nothing is selected.
	 *
	 * @param name the component name, {@code plugin:<id>:<action>}, used by tests
	 */
	protected final JMenuItem searchItem(String text, String name, Supplier<? extends Search> factory) {
		JMenuItem item = new JMenuItem(text);
		item.setName(name);
		item.addActionListener(e -> {
			SearchCallback callback = getCallback();
			if (callback == null) {
				return;
			}
			Selection selection = callback.getSelection();
			if (selection == null || selection.isEmpty()) {
				return;
			}
			Search search = factory.get();
			search.setUniqueSearchRequests(selection.toObjectArray());
			callback.startSearch(search);
		});
		return item;
	}

	/** A submenu with one {@link #searchItem} per species. */
	protected final JMenu speciesMenu(String text, String name, java.util.function.Function<Species, ? extends Search> factory,
			Species... species) {
		JMenu menu = new JMenu(text);
		menu.setName(name);
		for (Species s : species) {
			menu.add(searchItem(s.label(), name + ":" + s.name().toLowerCase(java.util.Locale.ROOT), () -> factory.apply(s)));
		}
		return menu;
	}
}
