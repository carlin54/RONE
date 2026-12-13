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

import javax.swing.JMenu;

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
}
