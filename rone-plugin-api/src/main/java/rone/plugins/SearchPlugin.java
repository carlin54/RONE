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

import org.pf4j.Plugin;
import org.pf4j.PluginWrapper;

/**
 * Base class for a RONE search plugin. A plugin zip contains one subclass of this class
 * (named in the {@code Plugin-Class} manifest entry) and one or more
 * {@link SearchExtension}s annotated with {@code @org.pf4j.Extension}.
 */
public abstract class SearchPlugin extends Plugin {

	/** For plugins built against PF4J 3.7 (RONE 1.x). */
	@SuppressWarnings("deprecation")
	protected SearchPlugin(PluginWrapper wrapper) {
		super(wrapper);
	}

	protected SearchPlugin() {
		super();
	}
}
