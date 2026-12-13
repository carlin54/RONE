package rone.plugins;

import java.awt.Component;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import javax.swing.JMenu;
import javax.swing.JMenuItem;

/** Test helper: finds a plugin menu item by component name and clicks it with a selection. */
public final class MenuProbe {

	private MenuProbe() {
	}

	/** Every menu item (not submenu) under {@code menu}, depth first, by component name. */
	public static List<String> itemNames(JMenu menu) {
		List<String> names = new ArrayList<>();
		collect(menu, names);
		return names;
	}

	private static void collect(JMenu menu, List<String> names) {
		for (Component c : menu.getMenuComponents()) {
			if (c instanceof JMenu) {
				collect((JMenu) c, names);
			} else if (c instanceof JMenuItem) {
				names.add(c.getName());
			}
		}
	}

	public static JMenuItem find(JMenu menu, String name) {
		for (Component c : menu.getMenuComponents()) {
			if (name.equals(c.getName()) && !(c instanceof JMenu)) {
				return (JMenuItem) c;
			}
			if (c instanceof JMenu) {
				JMenuItem found = find((JMenu) c, name);
				if (found != null) {
					return found;
				}
			}
		}
		return null;
	}

	/** Clicks the named item with these genes selected and returns the searches it started. */
	public static List<Search> click(SearchExtension extension, String name, String... genes) {
		List<Search> started = new ArrayList<>();
		List<Object[]> rows = new ArrayList<>();
		for (String g : genes) {
			rows.add(new Object[] { g });
		}
		extension.setSearchCallback(new SearchCallback() {
			@Override
			public void startSearch(Search search) {
				started.add(search);
			}

			@Override
			public Selection getSelection() {
				return new Selection(new String[] { "Gene" }, rows);
			}
		});
		JMenuItem item = find(extension.getMenu(), name);
		if (item == null) {
			throw new AssertionError("No menu item " + name + " in " + itemNames(extension.getMenu()));
		}
		item.doClick();
		return started;
	}

	public static List<String> list(String... s) {
		return Arrays.asList(s);
	}
}
