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

import java.awt.EventQueue;
import java.awt.Image;
import java.awt.event.ActionEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;

import javax.swing.AbstractAction;
import javax.swing.BoxLayout;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;
import javax.swing.filechooser.FileNameExtensionFilter;

import org.pf4j.DefaultPluginManager;
import org.pf4j.PluginManager;
import org.pf4j.PluginWrapper;

import jp.sbi.garuda.backend.POJOs.CompatibleGadgetDetails;
import jp.sbi.garuda.backend.net.exception.GarudaConnectionNotInitializedException;
import jp.sbi.garuda.backend.net.exception.NetworkConnectionException;
import rone.filemanager.AppPaths;
import rone.filemanager.Database;
import rone.filemanager.FileManager;
import rone.filemanager.FileManager.ImportFormat;
import rone.filemanager.ImportSettings;
import rone.filemanager.TableData;
import rone.garuda.GarudaHandler;
import rone.garuda.IncomingDataImporter;
import rone.plugins.Search;
import rone.plugins.SearchCallback;
import rone.plugins.SearchExtension;
import rone.plugins.Selection;

/**
 * RONE's main window: the menu bar and the tabbed table area.
 *
 * <pre>
 * File   Import &gt; from File
 *        Export &gt; to File | to Table | to Garuda &gt; as Genelist/Ensemble (txt/csv)
 *        Close
 * Table  Join Table
 * Plugins  one menu per installed search plugin
 * </pre>
 */
public final class MainWindow implements GarudaHandler.Listener {

	/** The formats offered under File &gt; Export &gt; to Garuda. */
	enum GarudaExport {
		GENELIST_TXT("as Genelist (txt)", "genelist", "txt"),
		ENSEMBLE_TXT("as Ensemble (txt)", "ensemble", "txt"),
		GENELIST_CSV("as Genelist (csv)", "genelist", "csv"),
		ENSEMBLE_CSV("as Ensemble (csv)", "ensemble", "csv");

		final String mLabel;
		final String mFormat;
		final String mExtension;

		GarudaExport(String label, String format, String extension) {
			mLabel = label;
			mFormat = format;
			mExtension = extension;
		}
	}

	/** How the window is started. Tests turn Garuda and plugins off. */
	public static final class Options {
		AppPaths mPaths = AppPaths.current();
		Database mDatabase;
		boolean mConnectToGaruda = true;
		boolean mLoadPlugins = true;
		boolean mExitOnClose = true;
		boolean mShowWelcome = true;
		java.nio.file.Path mSettingsFile = HelpDialogs.defaultSettingsFile();
		HelpDialogs.Browser mBrowser = HelpDialogs.SYSTEM_BROWSER;

		public Options paths(AppPaths paths) {
			mPaths = Objects.requireNonNull(paths);
			return this;
		}

		public Options database(Database database) {
			mDatabase = database;
			return this;
		}

		public Options connectToGaruda(boolean connect) {
			mConnectToGaruda = connect;
			return this;
		}

		public Options loadPlugins(boolean load) {
			mLoadPlugins = load;
			return this;
		}

		public Options exitOnClose(boolean exit) {
			mExitOnClose = exit;
			return this;
		}

		/** Show the welcome prompt at start-up (unless the user turned it off). */
		public Options showWelcome(boolean show) {
			mShowWelcome = show;
			return this;
		}

		/** Where RONE's own preferences are kept (default {@code ~/.rone/settings.properties}). */
		public Options settingsFile(java.nio.file.Path file) {
			mSettingsFile = Objects.requireNonNull(file);
			return this;
		}

		Options browser(HelpDialogs.Browser browser) {
			mBrowser = Objects.requireNonNull(browser);
			return this;
		}
	}

	static final String TABBED_PANE_NAME = "TABBED_PANE";

	private final Options mOptions;
	private final JFrame mMainWindowJFrame;
	private final DatabaseTabbedPane mDatabaseTabbedPane;
	private final JMenuBar mMenuBar;
	private JMenu mnPlugins;
	private JMenu mnHelp;
	private TableJoinDialog mTableJoinDialog;
	private PluginManager mPluginManager;
	private volatile GarudaHandler mGarudaHandler;

	/** Where the file choosers open: the user's default folder (Documents on Windows), then the last one used. */
	private File mLastFolder;
	private Path mTempDir;

	public MainWindow() {
		this(new Options());
	}

	public MainWindow(Options options) {
		mOptions = options;
		try {
			mTempDir = options.mPaths.prepareTempDir();
		} catch (IOException e) {
			mTempDir = null;
		}

		mMainWindowJFrame = new JFrame("RONE");
		mMainWindowJFrame.setName("mainWindow");
		Image icon = Icons.appImage();
		if (icon != null) {
			mMainWindowJFrame.setIconImage(icon);
		}
		mMainWindowJFrame.setBounds(100, 100, 820, 540);
		mMainWindowJFrame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
		mMainWindowJFrame.addWindowListener(new WindowAdapter() {
			@Override
			public void windowClosed(WindowEvent e) {
				shutdown();
			}
		});

		Database database = options.mDatabase != null ? options.mDatabase : Database.getInstance();
		mDatabaseTabbedPane = new DatabaseTabbedPane(JTabbedPane.TOP, database);
		mDatabaseTabbedPane.setName(TABBED_PANE_NAME);
		mDatabaseTabbedPane.setErrorHandler(MainWindow::showError);
		mMainWindowJFrame.getContentPane().setLayout(new BoxLayout(mMainWindowJFrame.getContentPane(), BoxLayout.X_AXIS));
		mMainWindowJFrame.getContentPane().add(mDatabaseTabbedPane);

		mMenuBar = buildMenuBar();
		mMainWindowJFrame.setJMenuBar(mMenuBar);

		reloadPlugins();
		if (options.mConnectToGaruda) {
			connectToGaruda();
		}
	}

	public static void main(String[] args) {
		useSafeGraphics();
		EventQueue.invokeLater(() -> {
			try {
				MainWindow window = new MainWindow();
				window.getFrame().setVisible(true);
				// After the window is up, so Garuda sees RONE as started and data sent in meanwhile is queued.
				EventQueue.invokeLater(window::showWelcomeIfWanted);
			} catch (Exception exception) {
				showError(exception);
			}
		});
	}

	/**
	 * Turns off Java's Direct3D drawing on Windows unless the user chose otherwise with
	 * {@code -Dsun.java2d.d3d=...}. With it on, Java 8 left RONE's windows blank on a Windows 11 PC
	 * (NVIDIA RTX 3080, 5120x1440). Software drawing is plenty fast for tables. Must run before
	 * any window is created.
	 */
	static void useSafeGraphics() {
		if (System.getProperty("sun.java2d.d3d") == null) {
			System.setProperty("sun.java2d.d3d", "false");
		}
	}

	public JFrame getFrame() {
		return mMainWindowJFrame;
	}

	public DatabaseTabbedPane getTabbedPane() {
		return mDatabaseTabbedPane;
	}

	public TableJoinDialog getTableJoinDialog() {
		return mTableJoinDialog;
	}

	public GarudaHandler getGarudaHandler() {
		return mGarudaHandler;
	}

	// -------------------------------------------------------------------------------
	// Menus
	// -------------------------------------------------------------------------------

	private JMenuBar buildMenuBar() {
		JMenuBar menuBar = new JMenuBar();

		JMenu mnFile = menu("File", "menuFile");
		menuBar.add(mnFile);

		JMenu mnImport = menu("Import", "menuImport");
		mnFile.add(mnImport);
		mnImport.add(item(new Action("from File", this::importFromFile), "menuImportFromFile"));

		JMenu mnExport = menu("Export", "menuExport");
		mnFile.add(mnExport);
		mnExport.add(item(new Action("to File", this::exportToFile), "menuExportToFile"));
		mnExport.add(item(new Action("to Table", this::exportToTable), "menuExportToTable"));
		JMenu mnToGaruda = menu("to Garuda", "menuExportToGaruda");
		mnExport.add(mnToGaruda);
		for (GarudaExport export : GarudaExport.values()) {
			mnToGaruda.add(item(new Action(export.mLabel, () -> exportToGaruda(export)), "menuGaruda:" + export.name()));
		}

		mnFile.add(item(new Action("Close", this::close), "menuClose"));

		JMenu mnTable = menu("Table", "menuTable");
		menuBar.add(mnTable);
		mnTable.add(item(new Action("Join Table", this::showJoinDialog), "menuJoinTable"));

		mnHelp = menu("Help", "menuHelp");
		mnHelp.add(item(new Action("User Manual", () -> HelpDialogs.showManual(mMainWindowJFrame, mOptions.mBrowser)),
				"menuHelpManual"));
		mnHelp.add(item(new Action("Welcome Screen", () -> HelpDialogs.showWelcome(mMainWindowJFrame,
				mOptions.mBrowser, mOptions.mSettingsFile)), "menuHelpWelcome"));
		mnHelp.addSeparator();
		mnHelp.add(item(new Action("About RONE", () -> HelpDialogs.showAbout(mMainWindowJFrame, mOptions.mBrowser)),
				"menuHelpAbout"));
		menuBar.add(mnHelp);

		return menuBar;
	}

	private static JMenu menu(String text, String name) {
		JMenu menu = new JMenu(text);
		menu.setName(name);
		return menu;
	}

	private static JMenuItem item(AbstractAction action, String name) {
		JMenuItem item = new JMenuItem(action);
		item.setName(name);
		return item;
	}

	/** A menu action that reports any exception instead of letting it escape. */
	private static final class Action extends AbstractAction {
		private static final long serialVersionUID = 1L;
		private final transient Runnable mRun;

		Action(String name, Runnable run) {
			super(name);
			mRun = run;
		}

		@Override
		public void actionPerformed(ActionEvent e) {
			try {
				mRun.run();
			} catch (RuntimeException ex) {
				showError(ex);
			}
		}
	}

	// -------------------------------------------------------------------------------
	// Plugins
	// -------------------------------------------------------------------------------

	/** Passes plugin searches and selections between a plugin and the tab pane. */
	public class MainWindowSearchCallback implements SearchCallback {
		@Override
		public void startSearch(Search search) {
			SwingUtilities.invokeLater(() -> {
				try {
					mDatabaseTabbedPane.addSearch(search);
				} catch (SQLException e) {
					showError(e);
				}
			});
		}

		@Override
		public Selection getSelection() {
			return mDatabaseTabbedPane.getSelection();
		}
	}

	/** Shows the welcome prompt, unless the options or the user's "Don't show this again" say not to. */
	public void showWelcomeIfWanted() {
		if (mOptions.mShowWelcome && HelpDialogs.welcomeWanted(mOptions.mSettingsFile)) {
			HelpDialogs.showWelcome(mMainWindowJFrame, mOptions.mBrowser, mOptions.mSettingsFile);
		}
	}

	/** Loads the plugins from the plugins folder and rebuilds the Plugins menu. */
	public void reloadPlugins() {
		if (mPluginManager != null) {
			mPluginManager.stopPlugins();
			mPluginManager.unloadPlugins();
		}
		if (mnPlugins != null) {
			mMenuBar.remove(mnPlugins);
		}
		mnPlugins = menu("Plugins", "menuPlugins");
		// Plugins goes before Help, which stays the last menu.
		int helpIndex = mnHelp == null ? -1 : java.util.Arrays.asList(mMenuBar.getComponents()).indexOf(mnHelp);
		mMenuBar.add(mnPlugins, helpIndex);

		if (mOptions.mLoadPlugins) {
			mPluginManager = new DefaultPluginManager(mOptions.mPaths.pluginsDir());
			mPluginManager.loadPlugins();
			mPluginManager.startPlugins();
			for (SearchExtension extension : mPluginManager.getExtensions(SearchExtension.class)) {
				addSearchExtension(extension);
			}
		}
		if (mnPlugins.getMenuComponentCount() == 0) {
			JMenuItem none = new JMenuItem("No plugins installed");
			none.setName("menuNoPlugins");
			none.setEnabled(false);
			mnPlugins.add(none);
		}
		mMenuBar.revalidate();
	}

	/** Adds a plugin's menu to the Plugins menu. */
	public void addSearchExtension(SearchExtension extension) {
		extension.setSearchCallback(new MainWindowSearchCallback());
		JMenu menu = extension.getMenu();
		if (menu != null) {
			if (mnPlugins.getMenuComponentCount() == 1 && "menuNoPlugins".equals(mnPlugins.getMenuComponent(0).getName())) {
				mnPlugins.removeAll();
			}
			mnPlugins.add(menu);
		}
	}

	/** The ids of the plugins that started. */
	public List<String> getStartedPluginIds() {
		List<String> ids = new ArrayList<>();
		if (mPluginManager != null) {
			for (PluginWrapper plugin : mPluginManager.getStartedPlugins()) {
				ids.add(plugin.getPluginId());
			}
		}
		return ids;
	}

	// -------------------------------------------------------------------------------
	// File > Import
	// -------------------------------------------------------------------------------

	private void importFromFile() {
		JFileChooser chooser = new JFileChooser(mLastFolder);
		chooser.setName("importFileChooser");
		chooser.setDialogTitle("Import");
		if (chooser.showOpenDialog(mMainWindowJFrame) != JFileChooser.APPROVE_OPTION) {
			return;
		}
		File file = chooser.getSelectedFile();
		mLastFolder = chooser.getCurrentDirectory();
		if (file == null || !file.isFile()) {
			message("Import error", "The file does not exist.", JOptionPane.ERROR_MESSAGE);
			return;
		}
		ImportFormat format = (ImportFormat) JOptionPane.showInputDialog(mMainWindowJFrame,
				"Choose the format of " + file.getName() + ":", "File Type", JOptionPane.PLAIN_MESSAGE, null,
				ImportFormat.values(), ImportFormat.guess(file.getName()));
		if (format == null) {
			return;
		}
		importFile(file, format);
	}

	/** Loads a file into a new tab named after the file. */
	public DatabaseTabbedPane.Tab importFile(File file, ImportFormat format) {
		try {
			TableData data = FileManager.loadTable(file, format);
			if (data.getColumnCount() == 0) {
				message("Import error", file.getName() + " is empty.", JOptionPane.ERROR_MESSAGE);
				return null;
			}
			return mDatabaseTabbedPane.addTab(file.getName(), data.getHeaders(), null, data.getRows());
		} catch (IOException | SQLException e) {
			showError(e);
			return null;
		}
	}

	// -------------------------------------------------------------------------------
	// File > Export
	// -------------------------------------------------------------------------------

	private void exportToFile() {
		DatabaseTabbedPane.Tab tab = mDatabaseTabbedPane.getActiveTab();
		if (tab == null) {
			message("Export error", "No table to export data from.", JOptionPane.ERROR_MESSAGE);
			return;
		}
		JFileChooser chooser = new JFileChooser(mLastFolder);
		chooser.setName("exportFileChooser");
		chooser.setDialogTitle("Export to File");
		chooser.setFileFilter(new FileNameExtensionFilter("Comma-Separated Value Files", "csv"));
		if (chooser.showSaveDialog(mMainWindowJFrame) != JFileChooser.APPROVE_OPTION || chooser.getSelectedFile() == null) {
			return;
		}
		mLastFolder = chooser.getCurrentDirectory();
		File file = FileManager.withCsvExtension(chooser.getSelectedFile());
		if (file.exists()) {
			int answer = JOptionPane.showConfirmDialog(mMainWindowJFrame, file.getName() + " already exists. Replace it?",
					"Export to File", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
			if (answer != JOptionPane.YES_OPTION) {
				return;
			}
		}
		exportTab(tab, file);
	}

	/**
	 * Writes the selected cells of a tab to a CSV file, or the whole table (in its current
	 * sort order) if nothing is selected.
	 */
	public boolean exportTab(DatabaseTabbedPane.Tab tab, File file) {
		String[] headers;
		List<Object[]> rows;
		if (tab.hasSelection()) {
			headers = tab.getSelectedColumnIdentifers();
			rows = tab.getSelectedRows();
		} else {
			headers = tab.getColumnIdentifers();
			rows = tab.getRowsInViewOrder();
		}
		try {
			FileManager.exportCSV(file, headers, rows);
			return true;
		} catch (IOException e) {
			showError(e);
			return false;
		}
	}

	private void exportToTable() {
		if (!mDatabaseTabbedPane.hasTab()) {
			message("Export error", "No table to export data from.", JOptionPane.ERROR_MESSAGE);
			return;
		}
		if (!mDatabaseTabbedPane.hasSelection()) {
			message("Export error", "No selection from table. Select values from table to export to another tab.",
					JOptionPane.ERROR_MESSAGE);
			return;
		}
		String newTableName = JOptionPane.showInputDialog(mMainWindowJFrame, "New table name:");
		if (newTableName == null || newTableName.trim().isEmpty()) {
			return;
		}
		exportSelectionToTable(newTableName.trim());
	}

	/** Copies the active tab's selected cells into a new tab. */
	public DatabaseTabbedPane.Tab exportSelectionToTable(String newTableName) {
		DatabaseTabbedPane.Tab tab = mDatabaseTabbedPane.getActiveTab();
		try {
			return mDatabaseTabbedPane.addTab(newTableName, tab.getSelectedColumnIdentifers(), null, tab.getSelectedRows());
		} catch (SQLException e) {
			showError(e);
			return null;
		}
	}

	boolean hasValidSelection() {
		if (mDatabaseTabbedPane.isEmpty()) {
			message("RONE", "There is no data in the table.", JOptionPane.INFORMATION_MESSAGE);
			return false;
		}
		if (!mDatabaseTabbedPane.hasSelection()) {
			message("RONE", "Select data from the table to use.", JOptionPane.INFORMATION_MESSAGE);
			return false;
		}
		return true;
	}

	// -------------------------------------------------------------------------------
	// Garuda
	// -------------------------------------------------------------------------------

	private boolean isConnectedToGaruda() {
		GarudaHandler handler = mGarudaHandler;
		return handler != null && handler.isConnected();
	}

	/** Tries to connect to a running Garuda core. Returns false if Garuda is not running. */
	public boolean connectToGaruda() {
		GarudaHandler old = mGarudaHandler;
		if (old != null) {
			old.close();
		}
		try {
			mGarudaHandler = new GarudaHandler(mMainWindowJFrame, this, this::loadImportSettings);
			return true;
		} catch (GarudaConnectionNotInitializedException | NetworkConnectionException | RuntimeException e) {
			mGarudaHandler = null;
			return false;
		}
	}

	private ImportSettings loadImportSettings() {
		try {
			return ImportSettings.load(mOptions.mPaths.configFile());
		} catch (IOException e) {
			showError(e);
			return ImportSettings.empty();
		}
	}

	private void exportToGaruda(GarudaExport export) {
		if (!hasValidSelection()) {
			return;
		}
		if (!isConnectedToGaruda() && !connectToGaruda()) {
			message("Connection Error", "Unable to connect to the Garuda Platform.\nOpen the Garuda Platform to connect.",
					JOptionPane.ERROR_MESSAGE);
			return;
		}
		try {
			File file = writeSelectionForGaruda(export);
			mGarudaHandler.discover(file, export.mFormat);
		} catch (IOException e) {
			showError(e);
		}
	}

	/** Writes every selected cell, one per line, to a file in the temp folder. */
	File writeSelectionForGaruda(GarudaExport export) throws IOException {
		Path dir = mTempDir != null ? mTempDir : mOptions.mPaths.prepareTempDir();
		mTempDir = dir;
		List<String> lines = new ArrayList<>();
		for (Object cell : mDatabaseTabbedPane.getSelection().toObjectArray()) {
			if (cell != null && !cell.toString().trim().isEmpty()) {
				lines.add(cell.toString());
			}
		}
		Path file = dir.resolve(export.mFormat + "_" + System.currentTimeMillis() + "." + export.mExtension);
		FileManager.writeLines(file, lines);
		file.toFile().deleteOnExit();
		return file.toFile();
	}

	@Override
	public boolean confirmImport(IncomingDataImporter.Request request) {
		AtomicBoolean accepted = new AtomicBoolean();
		runOnEdtAndWait(() -> {
			Object[] options = { "Continue", "Cancel" };
			int answer = JOptionPane.showOptionDialog(mMainWindowJFrame,
					request.senderName() + " sent RONE a file. Import it as a new table?\n\n"
							+ "File Name: " + request.fileName() + "\n"
							+ "File Format: " + request.fileFormat() + "\n"
							+ "Sender Name: " + request.senderName() + "\n"
							+ "Sender ID: " + request.senderId() + "\n"
							+ "File Location: " + request.file().getAbsolutePath() + "\n\n"
							+ "To import this gadget's data without asking, add an import setting for it to config.txt.",
					"Garuda Import", JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE, null, options, options[0]);
			accepted.set(answer == 0);
		});
		return accepted.get();
	}

	@Override
	public void dataImported(IncomingDataImporter.Result result) {
		SwingUtilities.invokeLater(() -> {
			try {
				mDatabaseTabbedPane.addTab(result.tableName(), result.data().getHeaders(), null, result.data().getRows());
				mMainWindowJFrame.toFront();
			} catch (SQLException e) {
				showError(e);
			}
		});
	}

	@Override
	public void importFailed(IncomingDataImporter.Request request, Exception cause) {
		showError(cause);
	}

	@Override
	public void activated() {
		// Nothing to show: RONE is now connected.
	}

	@Override
	public void activationFailed(String responseCode) {
		SwingUtilities.invokeLater(() -> message("Garuda Error", "Activation failed (code " + responseCode + ").",
				JOptionPane.ERROR_MESSAGE));
	}

	@Override
	public void compatibleGadgetsFound(List<CompatibleGadgetDetails> gadgets) {
		SwingUtilities.invokeLater(() -> {
			GarudaHandler handler = mGarudaHandler;
			if (handler != null && handler.getGarudaGlassPanel() != null) {
				handler.getGarudaGlassPanel().showPanel(gadgets);
			}
		});
	}

	@Override
	public void discoveryFailed(String message) {
		SwingUtilities.invokeLater(() -> message("Garuda Error", message, JOptionPane.ERROR_MESSAGE));
	}

	// -------------------------------------------------------------------------------
	// Table > Join, File > Close
	// -------------------------------------------------------------------------------

	private void showJoinDialog() {
		if (mTableJoinDialog == null) {
			mTableJoinDialog = new TableJoinDialog(mDatabaseTabbedPane);
		}
		if (!mTableJoinDialog.isVisible()) {
			mTableJoinDialog.clearForm();
			mTableJoinDialog.setLocationRelativeTo(mMainWindowJFrame);
			mTableJoinDialog.setVisible(true);
		}
		mTableJoinDialog.toFront();
	}

	private void close() {
		mMainWindowJFrame.dispose();
	}

	private boolean mShutDown;

	/** Releases everything: dialogs, background threads, plugins, the Garuda connection. */
	void shutdown() {
		if (mShutDown) {
			return;
		}
		mShutDown = true;
		if (mTableJoinDialog != null) {
			mTableJoinDialog.destroy();
		}
		mDatabaseTabbedPane.shutdown();
		if (mPluginManager != null) {
			mPluginManager.stopPlugins();
		}
		GarudaHandler handler = mGarudaHandler;
		if (handler != null) {
			handler.close();
		}
		if (mOptions.mExitOnClose) {
			System.exit(0);
		}
	}

	// -------------------------------------------------------------------------------
	// Messages
	// -------------------------------------------------------------------------------

	private void message(String title, String text, int type) {
		JOptionPane.showMessageDialog(mMainWindowJFrame, text, title, type);
	}

	private static void runOnEdtAndWait(Runnable runnable) {
		if (SwingUtilities.isEventDispatchThread()) {
			runnable.run();
			return;
		}
		try {
			SwingUtilities.invokeAndWait(runnable);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		} catch (InvocationTargetException e) {
			showError(e.getCause() instanceof Exception ? (Exception) e.getCause() : e);
		}
	}

	/** Shows an error window. Safe to call from any thread. */
	public static void showError(final Exception exceptionError) {
		exceptionError.printStackTrace();
		EventQueue.invokeLater(() -> new ErrorDialog(exceptionError));
	}
}
