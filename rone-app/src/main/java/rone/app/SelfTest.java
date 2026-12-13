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
package rone.app;

import java.io.PrintStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.pf4j.DefaultPluginManager;
import org.pf4j.PluginManager;
import org.pf4j.PluginWrapper;

import rone.filemanager.AppPaths;
import rone.filemanager.Database;
import rone.filemanager.ImportSettings;
import rone.plugins.SearchExtension;

/**
 * A check that needs no display and no network: {@code java -cp RONE.jar rone.app.SelfTest}.
 * It reports the Java version, the GarudaSDK on the class path, config.txt, the plugins
 * that load, and runs every join type on a small in-memory database. Exit code 0 means
 * everything worked. Used by CI on Java 8 and useful for checking an installed gadget.
 */
public final class SelfTest {

	private SelfTest() {
	}

	public static void main(String[] args) {
		int failures = run(AppPaths.current(), System.out);
		System.exit(failures == 0 ? 0 : 1);
	}

	/** Runs the checks, printing one line each. Returns the number that failed. */
	public static int run(AppPaths paths, PrintStream out) {
		List<String> failed = new ArrayList<>();
		out.println("RONE self-test");
		out.println("  Java " + System.getProperty("java.version") + " (" + System.getProperty("java.vendor") + ")");
		out.println("  Home " + paths.home());

		check(out, failed, "GarudaSDK on the class path", () -> {
			Class.forName("jp.sbi.garuda.backend.GarudaBackend");
			return "jp.sbi.garuda.backend.GarudaBackend found";
		});

		check(out, failed, "config.txt", () -> {
			ImportSettings.load(paths.configFile());
			return paths.configFile().toFile().isFile() ? "read " + paths.configFile() : "none (optional)";
		});

		check(out, failed, "plugins", () -> {
			if (!paths.pluginsDir().toFile().isDirectory()) {
				return "no plugins folder (optional)";
			}
			PluginManager manager = new DefaultPluginManager(paths.pluginsDir());
			try {
				manager.loadPlugins();
				manager.startPlugins();
				List<String> loaded = new ArrayList<>();
				for (PluginWrapper plugin : manager.getStartedPlugins()) {
					loaded.add(plugin.getPluginId() + " " + plugin.getDescriptor().getVersion());
				}
				List<String> menus = new ArrayList<>();
				for (SearchExtension extension : manager.getExtensions(SearchExtension.class)) {
					menus.add(extension.getMenu().getText());
				}
				if (manager.getPlugins().size() != manager.getStartedPlugins().size()) {
					throw new IllegalStateException(manager.getPlugins().size() - manager.getStartedPlugins().size()
							+ " plugin(s) failed to start; started: " + loaded);
				}
				return "started " + loaded + ", menus " + menus;
			} finally {
				manager.stopPlugins();
				manager.unloadPlugins();
			}
		});

		check(out, failed, "database and all join types", () -> {
			try (Database db = Database.createInMemory()) {
				Database.Table a = db.createTable("A", new String[] { "Gene", "Score" });
				a.insertRows(Arrays.asList(new Object[] { "TP53", "1" }, new Object[] { "EGFR", "2" }));
				Database.Table b = db.createTable("B", new String[] { "Gene", "Pathway" });
				b.insertRows(Arrays.asList(new Object[] { "EGFR", "ErbB" }, new Object[] { "MYC", "Cell cycle" }));
				StringBuilder counts = new StringBuilder();
				for (Database.Join.Type type : Database.Join.Type.values()) {
					Database.Join join = db.createJoin(a, new int[] { 0, 1 }, new int[] { 0 }, b, new int[] { 1 },
							new int[] { 0 }, type);
					counts.append(type).append('=').append(db.join(join).size()).append(' ');
				}
				String expected = "LEFT_INCLUSIVE=2 LEFT_EXCLUSIVE=1 RIGHT_INCLUSIVE=2 RIGHT_EXCLUSIVE=1 "
						+ "FULL_OUTER_INCLUSIVE=3 FULL_OUTER_EXCLUSIVE=2 INNER=1";
				if (!counts.toString().trim().equals(expected)) {
					throw new IllegalStateException("expected " + expected + " but got " + counts);
				}
				return counts.toString().trim();
			}
		});

		out.println(failed.isEmpty() ? "All checks passed." : failed.size() + " check(s) failed: " + failed);
		return failed.size();
	}

	private interface Check {
		String run() throws Exception;
	}

	private static void check(PrintStream out, List<String> failed, String name, Check check) {
		try {
			out.println("  OK   " + name + ": " + check.run());
		} catch (Throwable e) {
			failed.add(name);
			out.println("  FAIL " + name + ": " + e);
		}
	}
}
