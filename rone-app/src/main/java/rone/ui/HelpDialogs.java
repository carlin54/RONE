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
package rone.ui;

import java.awt.Component;
import java.awt.Desktop;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;

import javax.swing.BoxLayout;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JPanel;

import javax.swing.JOptionPane;

/**
 * The Help menu's two prompts: where the user manual is (with a button that opens it), and
 * About RONE (version, author, licence, project page), plus the welcome prompt shown when RONE
 * starts. Nothing opens a browser without the user pressing a button first.
 */
final class HelpDialogs {

	static final String REPOSITORY_URL = "https://github.com/carlin54/RONE";
	static final String MANUAL_URL = REPOSITORY_URL + "#readme";
	static final String AUTHOR = "Carlin R. Connell";

	static final String OPEN_MANUAL = "Open Manual";
	static final String OPEN_PROJECT_PAGE = "Open Project Page";
	static final String COPY_LINK = "Copy Link";
	static final String CLOSE = "Close";

	/** Opens a web address. Tests replace it so no browser starts. */
	interface Browser {
		void open(URI uri) throws Exception;
	}

	/** The system browser, through java.awt.Desktop. */
	static final Browser SYSTEM_BROWSER = uri -> {
		if (!Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
			throw new UnsupportedOperationException("This system cannot open a web browser from Java.");
		}
		Desktop.getDesktop().browse(uri);
	};

	private HelpDialogs() {
	}

	/** RONE's version, from the version.properties the build writes, or "development build". */
	static String version() {
		try (InputStream in = HelpDialogs.class.getResourceAsStream("/rone/version.properties")) {
			if (in != null) {
				Properties p = new Properties();
				p.load(in);
				String v = p.getProperty("version", "").trim();
				if (!v.isEmpty() && !v.startsWith("${")) {
					return v;
				}
			}
		} catch (IOException e) {
			// fall through
		}
		return "development build";
	}

	static String manualMessage() {
		return "The RONE user manual is on GitHub, with step-by-step pictures for\n"
				+ "importing, sorting, searching, joining and working with other gadgets:\n\n"
				+ MANUAL_URL + "\n\n"
				+ "Open it in your web browser?";
	}

	static String aboutMessage() {
		return "RONE " + version() + "\n"
				+ "Organises data from several sources into tables you can sort, join and search,\n"
				+ "and shares them with other gadgets on the Garuda platform.\n\n"
				+ "Author: " + AUTHOR + "\n"
				+ "Project page and manual: " + REPOSITORY_URL + "\n"
				+ "Licence: GNU General Public License v3\n\n"
				+ "Built with GarudaSDK 2.0, HSQLDB and PF4J.\n"
				+ "Java " + System.getProperty("java.version");
	}

	static final String WELCOME_HIDE_KEY = "welcome.hide";
	static final String DONT_SHOW_AGAIN = "Don't show this again";

	/** Where RONE keeps its own preferences: {@code ~/.rone/settings.properties}. */
	static Path defaultSettingsFile() {
		return Paths.get(System.getProperty("user.home"), ".rone", "settings.properties");
	}

	static String welcomeMessage() {
		return "Welcome to RONE " + version() + ".\n\n"
				+ "RONE organises data from several sources into tables you can sort, join,\n"
				+ "search in Reactome, TargetMine, InterMine, Ensembl, UniProt, g:Profiler,\n"
				+ "STRING and NCBI, and share with other Garuda gadgets.\n\n"
				+ "Author: " + AUTHOR + "\n"
				+ "User manual (with pictures): " + MANUAL_URL + "\n\n"
				+ "You can open the manual at any time from Help \u203a User Manual.";
	}

	/** True unless the user ticked "Don't show this again". An unreadable file counts as not ticked. */
	static boolean welcomeWanted(Path settingsFile) {
		return !Boolean.parseBoolean(load(settingsFile).getProperty(WELCOME_HIDE_KEY, "false"));
	}

	static void setWelcomeHidden(Path settingsFile, boolean hidden) throws IOException {
		Properties p = load(settingsFile);
		p.setProperty(WELCOME_HIDE_KEY, Boolean.toString(hidden));
		Files.createDirectories(settingsFile.toAbsolutePath().getParent());
		try (OutputStream out = Files.newOutputStream(settingsFile)) {
			p.store(out, "RONE preferences");
		}
	}

	private static Properties load(Path settingsFile) {
		Properties p = new Properties();
		if (settingsFile != null && Files.isRegularFile(settingsFile)) {
			try (InputStream in = Files.newInputStream(settingsFile)) {
				p.load(in);
			} catch (IOException | IllegalArgumentException e) {
				// A damaged preferences file must not stop RONE starting.
			}
		}
		return p;
	}

	/**
	 * The prompt shown when RONE starts: what RONE is, who wrote it, and where the manual is,
	 * with a "Don't show this again" box that is remembered in {@code settingsFile}.
	 */
	static void showWelcome(Component parent, Browser browser, Path settingsFile) {
		JPanel panel = new JPanel();
		panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
		for (String line : welcomeMessage().split("\n", -1)) {
			JLabel label = new JLabel(line.isEmpty() ? " " : line);
			label.setAlignmentX(Component.LEFT_ALIGNMENT);
			panel.add(label);
		}
		JCheckBox dontShow = new JCheckBox(DONT_SHOW_AGAIN);
		dontShow.setName("welcomeDontShowAgain");
		dontShow.setAlignmentX(Component.LEFT_ALIGNMENT);
		panel.add(new JLabel(" "));
		panel.add(dontShow);
		Object[] options = { OPEN_MANUAL, CLOSE };
		int answer = JOptionPane.showOptionDialog(parent, panel, "Welcome to RONE", JOptionPane.DEFAULT_OPTION,
				JOptionPane.INFORMATION_MESSAGE, Icons.load(Icons.APP_ICON), options, options[1]);
		if (dontShow.isSelected()) {
			try {
				setWelcomeHidden(settingsFile, true);
			} catch (IOException e) {
				// Not fatal: the welcome simply shows again next time.
			}
		}
		if (answer == 0) {
			open(parent, "Welcome to RONE", MANUAL_URL, browser);
		}
	}

	/** Asks whether to open the manual, and opens it if the user agrees. */
	static void showManual(Component parent, Browser browser) {
		prompt(parent, "RONE User Manual", manualMessage(), OPEN_MANUAL, MANUAL_URL, browser);
	}

	static void showAbout(Component parent, Browser browser) {
		prompt(parent, "About RONE", aboutMessage(), OPEN_PROJECT_PAGE, REPOSITORY_URL, browser);
	}

	private static void prompt(Component parent, String title, String message, String openLabel, String url,
			Browser browser) {
		Object[] options = { openLabel, COPY_LINK, CLOSE };
		int answer = JOptionPane.showOptionDialog(parent, message, title, JOptionPane.DEFAULT_OPTION,
				JOptionPane.INFORMATION_MESSAGE, Icons.load(Icons.APP_ICON), options, options[0]);
		if (answer == 0) {
			open(parent, title, url, browser);
		} else if (answer == 1) {
			copy(url);
		}
	}

	private static void open(Component parent, String title, String url, Browser browser) {
		try {
			browser.open(URI.create(url));
		} catch (Exception e) {
			copy(url);
			JOptionPane.showMessageDialog(parent, "Could not open a web browser (" + e.getMessage() + ").\n"
					+ "The link has been copied; paste it into your browser:\n" + url, title,
					JOptionPane.WARNING_MESSAGE);
		}
	}

	static void copy(String text) {
		try {
			Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(text), null);
		} catch (IllegalStateException | java.awt.HeadlessException e) {
			// The clipboard is busy or absent; the link is still shown in the dialog.
		}
	}
}
