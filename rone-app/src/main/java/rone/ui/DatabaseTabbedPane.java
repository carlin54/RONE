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

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.RowSorter;
import javax.swing.SortOrder;
import javax.swing.SwingUtilities;
import javax.swing.plaf.basic.BasicButtonUI;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import javax.swing.table.TableColumnModel;
import javax.swing.table.TableModel;
import javax.swing.table.TableRowSorter;

import rone.filemanager.Database;
import rone.plugins.Search;
import rone.plugins.Selection;

/**
 * The tabbed area of the main window. Each tab shows one table stored in the
 * {@link Database}. Tabs are filled in three ways: imported data, search plugin results
 * (filled in the background as results arrive) and joins of two other tabs (run once
 * both inputs are ready).
 */
public class DatabaseTabbedPane extends JTabbedPane {

	private static final long serialVersionUID = 845770918437336262L;

	private final transient Database mDatabase;
	private final List<Tab> mDatabaseTabs = new CopyOnWriteArrayList<>();
	private final transient ExecutorService mJoinExecutor = Executors.newSingleThreadExecutor(daemonThreads("rone-join"));
	private transient Consumer<Exception> mErrorHandler = MainWindow::showError;

	public DatabaseTabbedPane(int position) {
		this(position, Database.getInstance());
	}

	public DatabaseTabbedPane(int position, Database database) {
		super(position);
		mDatabase = Objects.requireNonNull(database, "database");
	}

	static java.util.concurrent.ThreadFactory daemonThreads(String prefix) {
		AtomicInteger count = new AtomicInteger();
		return runnable -> {
			Thread thread = new Thread(runnable, prefix + "-" + count.incrementAndGet());
			thread.setDaemon(true);
			return thread;
		};
	}

	/** Where background errors (failed joins, failed searches) are reported. */
	public void setErrorHandler(Consumer<Exception> errorHandler) {
		mErrorHandler = Objects.requireNonNull(errorHandler, "errorHandler");
	}

	private void reportError(Exception e) {
		mErrorHandler.accept(e);
	}

	public Database getDatabase() {
		return mDatabase;
	}

	public boolean isUniqueTabName(String name) {
		return getTab(name) == null;
	}

	/** {@code name}, or {@code name (1)}, {@code name (2)}... if a tab already has that name. */
	public String makeSafeTabName(String name) {
		String base = name == null || name.trim().isEmpty() ? "Table" : name.trim();
		String uniqueName = base;
		int i = 1;
		while (!isUniqueTabName(uniqueName)) {
			uniqueName = base + " (" + i + ")";
			i++;
		}
		return uniqueName;
	}

	/**
	 * Adds a tab holding the given rows. Must be called on the Swing event thread.
	 *
	 * @param primaryKeys ignored; kept for source compatibility
	 * @return the new tab
	 */
	public Tab addTab(String tabName, String[] columnIdentifiers, int[] primaryKeys, List<Object[]> rows) throws SQLException {
		Database.Table databaseTable = mDatabase.createTable(tabName, columnIdentifiers);
		try {
			databaseTable.insertRows(rows);
		} catch (SQLException | RuntimeException e) {
			mDatabase.removeTable(databaseTable);
			throw e;
		}
		Tab tab = new Tab(makeSafeTabName(tabName), columnIdentifiers);
		tab.setTable(databaseTable);
		tab.reloadFromDatabase();
		tab.setStatus(Tab.Status.AVAILABLE);
		addTab(tab);
		return tab;
	}

	/** Adds a tab (already set up) and selects it. */
	public void addTab(Tab tab) {
		mDatabaseTabs.add(tab);
		tab.mOwner = this;
		addTab(tab.getName(), tab);
		int index = indexOfComponent(tab);
		setTabComponentAt(index, tab.getHeader());
		tab.getTabButton().addActionListener(e -> removeTab(tab));
		setSelectedIndex(index);
	}

	/**
	 * Closes a tab: stops its search or join, drops its table, and also closes any join
	 * still waiting on it.
	 */
	public void removeTab(Tab removeTab) {
		if (!mDatabaseTabs.remove(removeTab)) {
			return;
		}
		removeTab.cancelWork();
		remove(removeTab);
		try {
			mDatabase.removeTable(removeTab.getDatabaseTable());
		} catch (SQLException e) {
			reportError(e);
		}
		for (Tab dependant : new ArrayList<>(mDatabaseTabs)) {
			if (dependant.dependsOn(removeTab)) {
				removeTab(dependant);
			}
		}
	}

	/** Closes every tab and stops background work. */
	public void closeAll() {
		for (Tab tab : new ArrayList<>(mDatabaseTabs)) {
			removeTab(tab);
		}
	}

	/** Stops background threads. The pane cannot run joins afterwards. */
	public void shutdown() {
		closeAll();
		mJoinExecutor.shutdownNow();
	}

	public boolean isEmpty() {
		return mDatabaseTabs.isEmpty();
	}

	public boolean hasTab() {
		return !mDatabaseTabs.isEmpty();
	}

	public boolean hasSelection() {
		Tab tab = getActiveTab();
		return tab != null && tab.hasSelection();
	}

	public boolean hasActiveTab() {
		return getActiveTab() != null;
	}

	public String[] getSelectedColumns() {
		Tab tab = getActiveTab();
		return tab == null ? new String[0] : tab.getSelectedColumnIdentifers();
	}

	public ArrayList<Object[]> getSelectedRows() {
		Tab tab = getActiveTab();
		return tab == null ? new ArrayList<>() : tab.getSelectedRows();
	}

	/** The selected cells of the active tab, as passed to search plugins. */
	public Selection getSelection() {
		return new Selection(getSelectedColumns(), getSelectedRows());
	}

	/** Tabs in the order they were added. */
	public List<Tab> getTabs() {
		return Collections.unmodifiableList(new ArrayList<>(mDatabaseTabs));
	}

	public Tab getTab(String tabName) {
		for (Tab tab : mDatabaseTabs) {
			if (tab.getName().equals(tabName)) {
				return tab;
			}
		}
		return null;
	}

	public Tab getActiveTab() {
		Component selected = getSelectedComponent();
		return selected instanceof Tab ? (Tab) selected : null;
	}

	// -------------------------------------------------------------------------------
	// Searches
	// -------------------------------------------------------------------------------

	/**
	 * Starts a plugin search in a new tab. The search's requests are split into batches of
	 * {@link Search#getMaximumSearchSize()} and run on {@link Search#getThreadPoolSize()}
	 * threads. Results are added to the tab as each batch finishes.
	 */
	public Tab addSearch(Search search) throws SQLException {
		String[] columns = search.getColumnIdentifers();
		Database.Table table = mDatabase.createTable(search.getTitle(), columns);
		Tab tab = new Tab(makeSafeTabName(search.getTitle()), columns);
		tab.setTable(table);
		tab.setStatus(Tab.Status.SEARCHING);
		addTab(tab);
		tab.startSearch(search);
		return tab;
	}

	// -------------------------------------------------------------------------------
	// Joins
	// -------------------------------------------------------------------------------

	/**
	 * Adds a tab that will hold the join of two tabs. The join runs in the background as
	 * soon as both tabs have their data (searches may still be running).
	 *
	 * @param selectA column names of tab A to keep
	 * @param keyA    column names of tab A that must equal the matching entry of {@code keyB}
	 */
	public Tab addJoinOperations(String tableName,
			Tab tabA, String[] selectA, String[] keyA,
			Tab tabB, String[] selectB, String[] keyB,
			Database.Join.Type joinType) {
		int[] aSelect = tabA.getColumnSelect(selectA);
		int[] aKey = tabA.getColumnSelect(keyA);
		int[] bSelect = tabB.getColumnSelect(selectB);
		int[] bKey = tabB.getColumnSelect(keyB);

		String[] columns = concatenate(selectA, selectB);
		Tab tabC = new Tab(makeSafeTabName(tableName), columns);
		tabC.setStatus(Tab.Status.WAITING);
		tabC.mInputs = Arrays.asList(tabA, tabB);
		addTab(tabC);

		CompletableFuture<Void> work = CompletableFuture
				.allOf(tabA.mReady, tabB.mReady)
				.thenApplyAsync(ignored -> {
					try {
						Database.Join join = mDatabase.createJoin(tabA.getDatabaseTable(), aSelect, aKey,
								tabB.getDatabaseTable(), bSelect, bKey, joinType);
						return mDatabase.joinAndCreate(tabC.getName(), join);
					} catch (SQLException e) {
						throw new java.util.concurrent.CompletionException(e);
					}
				}, mJoinExecutor)
				.thenAccept(table -> SwingUtilities.invokeLater(() -> {
					if (!mDatabaseTabs.contains(tabC)) {
						dropQuietly(table);
						return;
					}
					tabC.setTable(table);
					tabC.reloadFromDatabase();
					tabC.setStatus(Tab.Status.AVAILABLE);
				}));
		work.exceptionally(error -> {
			if (!(error instanceof java.util.concurrent.CancellationException)
					&& !(error.getCause() instanceof java.util.concurrent.CancellationException)) {
				Throwable cause = error.getCause() != null ? error.getCause() : error;
				SwingUtilities.invokeLater(() -> {
					tabC.setStatus(Tab.Status.FAILED);
					reportError(cause instanceof Exception ? (Exception) cause : new RuntimeException(cause));
				});
			}
			return null;
		});
		tabC.mWork = work;
		return tabC;
	}

	private void dropQuietly(Database.Table table) {
		try {
			mDatabase.removeTable(table);
		} catch (SQLException e) {
			// The tab is gone; nothing to tell the user.
		}
	}

	private static String[] concatenate(String[] a, String[] b) {
		String[] result = Arrays.copyOf(a, a.length + b.length);
		System.arraycopy(b, 0, result, a.length, b.length);
		return result;
	}

	// -------------------------------------------------------------------------------
	// Tab
	// -------------------------------------------------------------------------------

	/** One tab: a table view over one database table. */
	public static class Tab extends JScrollPane {

		private static final long serialVersionUID = -7182226718587775509L;

		public enum Status {
			/** Data loaded. */
			AVAILABLE,
			/** A join waiting for its input tabs. */
			WAITING,
			/** A plugin search still adding rows. */
			SEARCHING,
			/** A plugin search that has finished. */
			SEARCH_COMPLETE,
			/** A join or search that failed. */
			FAILED
		}

		private final String mName;
		private final String[] mColumnIdentifiers;
		private volatile Status mStatus = Status.WAITING;
		private final JTable mTable;
		private transient volatile Database.Table mDatabaseTable;
		private final ButtonTabComponent mHeader;
		private final List<RowSorter.SortKey> mSortKeys = new ArrayList<>();
		private final TableSortPopupMenu mSortMenu = new TableSortPopupMenu();
		private transient List<Object[]> mLoadedTable = new ArrayList<>();
		/** Completes when the tab's data is final (loaded, search finished or join done). */
		private final transient CompletableFuture<Void> mReady = new CompletableFuture<>();
		private transient volatile Future<?> mWork;
		private transient volatile ExecutorService mSearchExecutor;
		private transient List<Tab> mInputs = Collections.emptyList();
		private transient DatabaseTabbedPane mOwner;

		Tab(String name, String[] columnIdentifiers) {
			mName = name;
			mColumnIdentifiers = columnIdentifiers.clone();
			setName("tab:" + name);

			mHeader = new ButtonTabComponent(this);

			mTable = new JTable(newModel(Collections.emptyList()));
			mTable.setName("table:" + name);
			mTable.setCellSelectionEnabled(true);
			mTable.setRowSelectionAllowed(true);
			mTable.setColumnSelectionAllowed(true);
			mTable.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
			mTable.getTableHeader().setReorderingAllowed(false);
			installSorter();
			mTable.getTableHeader().addMouseListener(new TableHeaderMouseListener());
			mTable.addMouseListener(new MouseAdapter() {
				@Override
				public void mousePressed(MouseEvent e) {
					// Clicking a cell switches back from whole-column selection to cell selection.
					mTable.setRowSelectionAllowed(true);
					mTable.setColumnSelectionAllowed(true);
				}
			});
			getViewport().add(mTable);
		}

		private DefaultTableModel newModel(List<Object[]> rows) {
			DefaultTableModel model = new DefaultTableModel(mColumnIdentifiers, 0) {
				private static final long serialVersionUID = 1L;

				@Override
				public boolean isCellEditable(int row, int column) {
					return false;
				}
			};
			for (Object[] row : rows) {
				model.addRow(row);
			}
			return model;
		}

		private void installSorter() {
			TableRowSorter<TableModel> sorter = new TableRowSorter<TableModel>(mTable.getModel()) {
				@Override
				public void toggleSortOrder(int column) {
					// Sorting is done from the header's right-click menu, so that a left
					// click can select a column.
				}
			};
			for (int i = 0; i < mColumnIdentifiers.length; i++) {
				sorter.setComparator(i, CellComparator.INSTANCE);
			}
			sorter.setSortKeys(new ArrayList<>(mSortKeys));
			mTable.setRowSorter(sorter);
		}

		public Database.Table getDatabaseTable() {
			return mDatabaseTable;
		}

		public boolean hasDatabase() {
			return mDatabaseTable != null;
		}

		public boolean hasDatabaseTable() {
			return mDatabaseTable != null;
		}

		public boolean hasDataAvaliable() {
			return mStatus == Status.AVAILABLE || mStatus == Status.SEARCH_COMPLETE;
		}

		boolean dependsOn(Tab other) {
			return mInputs.contains(other);
		}

		/** The JTable showing this tab's data (for tests and plugins). */
		public JTable getTable() {
			return mTable;
		}

		public void setTable(Database.Table set) {
			mDatabaseTable = set;
		}

		/** Adds rows to the database table. Call {@link #reloadFromDatabase()} to show them. */
		public void insertRows(List<Object[]> rows) throws SQLException {
			mDatabaseTable.insertRows(rows);
		}

		/**
		 * Re-reads the rows from the database and shows them, keeping the sort order. Can be
		 * called from any thread; the view is updated on the Swing event thread.
		 */
		public void reloadFromDatabase() {
			Database.Table table = mDatabaseTable;
			if (table == null || !table.existsInDatabase()) {
				return;
			}
			List<Object[]> rows;
			try {
				rows = table.getTable();
			} catch (SQLException e) {
				if (mOwner != null) {
					mOwner.reportError(e);
				}
				return;
			}
			Runnable update = () -> {
				mLoadedTable = rows;
				mTable.setModel(newModel(rows));
				installSorter();
			};
			if (SwingUtilities.isEventDispatchThread()) {
				update.run();
			} else {
				SwingUtilities.invokeLater(update);
			}
		}

		/** Kept for source compatibility; same as {@link #reloadFromDatabase()}. */
		public void updateModel() {
			reloadFromDatabase();
		}

		/** All rows, in database order (not the on-screen sort order). */
		public ArrayList<Object[]> getRows() {
			return new ArrayList<>(mLoadedTable);
		}

		/** All rows in the order they are shown on screen. */
		public ArrayList<Object[]> getRowsInViewOrder() {
			ArrayList<Object[]> rows = new ArrayList<>(mTable.getRowCount());
			for (int i = 0; i < mTable.getRowCount(); i++) {
				rows.add(mLoadedTable.get(mTable.convertRowIndexToModel(i)));
			}
			return rows;
		}

		void setStatus(Status status) {
			mStatus = status;
			Runnable update = () -> {
				if (status == Status.SEARCHING || status == Status.WAITING) {
					mHeader.enableLoadingIcon();
				} else {
					mHeader.disableLoadingIcon();
				}
				mHeader.setFailed(status == Status.FAILED);
			};
			if (SwingUtilities.isEventDispatchThread()) {
				update.run();
			} else {
				SwingUtilities.invokeLater(update);
			}
			if (status == Status.AVAILABLE || status == Status.SEARCH_COMPLETE) {
				mReady.complete(null);
			} else if (status == Status.FAILED) {
				mReady.completeExceptionally(new IllegalStateException("Tab " + mName + " failed"));
			}
		}

		public Status getStatus() {
			return mStatus;
		}

		@Override
		public String getName() {
			return mName;
		}

		public ButtonTabComponent getHeader() {
			return mHeader;
		}

		public JButton getTabButton() {
			return mHeader.getTabButton();
		}

		/** Model column indexes for the given column names; -1 for a name not found. */
		public int[] getColumnSelect(String[] columnNames) {
			int[] indexes = new int[columnNames.length];
			for (int i = 0; i < columnNames.length; i++) {
				indexes[i] = Arrays.asList(mColumnIdentifiers).indexOf(columnNames[i]);
			}
			return indexes;
		}

		/** Column names, in column order. */
		public String[] getColumnIdentifers() {
			return mColumnIdentifiers.clone();
		}

		private int[] selectedModelColumns() {
			int[] cols = mTable.getSelectedColumns();
			for (int i = 0; i < cols.length; i++) {
				cols[i] = mTable.convertColumnIndexToModel(cols[i]);
			}
			return cols;
		}

		/** Names of the selected columns. */
		public String[] getSelectedColumnIdentifers() {
			int[] cols = selectedModelColumns();
			String[] names = new String[cols.length];
			for (int i = 0; i < cols.length; i++) {
				names[i] = mColumnIdentifiers[cols[i]];
			}
			return names;
		}

		/**
		 * The selected cells as rows, in screen order. When whole columns are selected (by
		 * clicking a header) every row is included.
		 */
		public ArrayList<Object[]> getSelectedRows() {
			int[] cols = selectedModelColumns();
			int[] viewRows;
			if (mTable.getRowSelectionAllowed()) {
				viewRows = mTable.getSelectedRows();
			} else {
				viewRows = new int[mTable.getRowCount()];
				for (int i = 0; i < viewRows.length; i++) {
					viewRows[i] = i;
				}
			}
			ArrayList<Object[]> selectedRows = new ArrayList<>(viewRows.length);
			for (int viewRow : viewRows) {
				Object[] source = mLoadedTable.get(mTable.convertRowIndexToModel(viewRow));
				Object[] row = new Object[cols.length];
				for (int j = 0; j < cols.length; j++) {
					row[j] = source[cols[j]];
				}
				selectedRows.add(row);
			}
			return selectedRows;
		}

		public boolean isEmpty() {
			return mTable.getModel().getRowCount() == 0;
		}

		public boolean hasSelection() {
			return mTable.getSelectedColumnCount() > 0 && (mTable.getSelectedRowCount() > 0 || !mTable.getRowSelectionAllowed());
		}

		/** Selects whole columns, as clicking (and Ctrl-clicking) headers does. */
		public void selectColumns(int... viewColumns) {
			mTable.setColumnSelectionAllowed(true);
			mTable.setRowSelectionAllowed(false);
			mTable.clearSelection();
			for (int column : viewColumns) {
				mTable.addColumnSelectionInterval(column, column);
			}
		}

		// ---- sorting ----

		/** The current sort keys, first key first. */
		public List<RowSorter.SortKey> getSortKeys() {
			return Collections.unmodifiableList(new ArrayList<>(mSortKeys));
		}

		/**
		 * Adds a column to the sort order, ascending. If the column is already part of the
		 * order, its direction is flipped instead.
		 */
		public void addSortColumn(int columnIndex) {
			boolean found = false;
			for (int i = 0; i < mSortKeys.size(); i++) {
				RowSorter.SortKey key = mSortKeys.get(i);
				if (key.getColumn() == columnIndex) {
					SortOrder flipped = key.getSortOrder() == SortOrder.ASCENDING ? SortOrder.DESCENDING : SortOrder.ASCENDING;
					mSortKeys.set(i, new RowSorter.SortKey(columnIndex, flipped));
					found = true;
				}
			}
			if (!found) {
				mSortKeys.add(new RowSorter.SortKey(columnIndex, SortOrder.ASCENDING));
			}
			mTable.getRowSorter().setSortKeys(new ArrayList<>(mSortKeys));
		}

		public void clearSortColumns() {
			mSortKeys.clear();
			mTable.getRowSorter().setSortKeys(null);
		}

		JPopupMenu getSortMenu() {
			return mSortMenu;
		}

		/** Right-click menu on a column header. */
		private class TableSortPopupMenu extends JPopupMenu {
			private static final long serialVersionUID = 1L;

			TableSortPopupMenu() {
				setName("sortMenu");
			}

			private String arrow(SortOrder order) {
				return order == SortOrder.DESCENDING ? "↓" : "↑";
			}

			/** Fills the menu for a right-click on {@code column} (a model index). */
			void build(int column) {
				removeAll();
				String columnName = mColumnIdentifiers[column];
				if (mSortKeys.isEmpty()) {
					add(item("Sort by " + columnName, e -> addSortColumn(column)));
					return;
				}
				boolean columnIsSorted = false;
				for (RowSorter.SortKey key : mSortKeys) {
					int sorted = key.getColumn();
					add(item(mColumnIdentifiers[sorted] + " (" + arrow(key.getSortOrder()) + ")", e -> addSortColumn(sorted)));
					columnIsSorted |= sorted == column;
				}
				if (!columnIsSorted) {
					add(item("Order by " + columnName, e -> addSortColumn(column)));
				}
				add(item("Clear", e -> clearSortColumns()));
			}

			private JMenuItem item(String text, java.awt.event.ActionListener action) {
				JMenuItem item = new JMenuItem(text);
				item.setName("sort:" + text);
				item.addActionListener(action);
				return item;
			}
		}

		private class TableHeaderMouseListener extends MouseAdapter {
			@Override
			public void mousePressed(MouseEvent e) {
				JTableHeader header = (JTableHeader) e.getSource();
				int viewColumn = header.columnAtPoint(e.getPoint());
				if (viewColumn < 0) {
					return;
				}
				if (SwingUtilities.isRightMouseButton(e) || e.isPopupTrigger()) {
					mSortMenu.build(mTable.convertColumnIndexToModel(viewColumn));
					mSortMenu.show(e.getComponent(), e.getX(), e.getY());
				} else if (SwingUtilities.isLeftMouseButton(e)) {
					selectColumn(viewColumn, e.isControlDown() || e.isMetaDown());
				}
			}

			@Override
			public void mouseReleased(MouseEvent e) {
				// Some platforms (macOS) report the popup trigger on release.
				if (e.isPopupTrigger() && !mSortMenu.isVisible()) {
					mousePressed(e);
				}
			}
		}

		/** Header click: select one column, or with Ctrl add/remove it from the selection. */
		void selectColumn(int viewColumn, boolean toggle) {
			boolean wasColumnMode = !mTable.getRowSelectionAllowed();
			mTable.setColumnSelectionAllowed(true);
			mTable.setRowSelectionAllowed(false);
			if (!toggle || !wasColumnMode) {
				mTable.setColumnSelectionInterval(viewColumn, viewColumn);
				return;
			}
			if (mTable.isColumnSelected(viewColumn)) {
				mTable.removeColumnSelectionInterval(viewColumn, viewColumn);
			} else {
				mTable.addColumnSelectionInterval(viewColumn, viewColumn);
			}
		}

		// ---- background work ----

		void cancelWork() {
			Future<?> work = mWork;
			if (work != null) {
				work.cancel(true);
			}
			ExecutorService executor = mSearchExecutor;
			if (executor != null) {
				executor.shutdownNow();
			}
			mReady.cancel(true);
		}

		void startSearch(Search search) {
			Object[] requests = search.getSelectionRequests();
			List<Object[]> batches = new ArrayList<>();
			if (requests != null) {
				int size = Math.max(1, search.getMaximumSearchSize());
				for (int start = 0; start < requests.length; start += size) {
					batches.add(Arrays.copyOfRange(requests, start, Math.min(requests.length, start + size)));
				}
			}
			ExecutorService executor = Executors.newFixedThreadPool(Math.max(1, search.getThreadPoolSize()),
					daemonThreads("rone-search"));
			mSearchExecutor = executor;
			AtomicInteger remaining = new AtomicInteger(batches.size());
			AtomicInteger errorsShown = new AtomicInteger();
			if (batches.isEmpty()) {
				executor.shutdown();
				setStatus(Status.SEARCH_COMPLETE);
				return;
			}
			for (Object[] batch : batches) {
				executor.submit(() -> {
					try {
						List<Object[]> results = search.getSearchResults(batch);
						if (results != null && !results.isEmpty() && !Thread.currentThread().isInterrupted()) {
							insertRows(fitRows(results));
							reloadFromDatabase();
						}
					} catch (Exception e) {
						// Show the first few failures only; a broken service fails every batch.
						if (errorsShown.incrementAndGet() <= 3 && mOwner != null && !executor.isShutdown()) {
							mOwner.reportError(e);
						}
					} finally {
						if (remaining.decrementAndGet() == 0 && !executor.isShutdown()) {
							executor.shutdown();
							setStatus(Status.SEARCH_COMPLETE);
						}
					}
					return null;
				});
			}
		}

		/** Pads or trims plugin result rows to this tab's column count. */
		private List<Object[]> fitRows(List<Object[]> rows) {
			List<Object[]> fitted = new ArrayList<>(rows.size());
			for (Object[] row : rows) {
				fitted.add(row.length == mColumnIdentifiers.length ? row : Arrays.copyOf(row, mColumnIdentifiers.length));
			}
			return fitted;
		}

		/** Waits until the tab's data is final. For tests. */
		public boolean awaitReady(long timeout, TimeUnit unit) {
			try {
				mReady.get(timeout, unit);
				return true;
			} catch (Exception e) {
				return false;
			}
		}

		@Override
		public String toString() {
			return "Tab[" + mName + ", " + mStatus + "]";
		}

		/** The tab title: name, loading spinner and close button. */
		public static class ButtonTabComponent extends JPanel {

			private static final long serialVersionUID = -1607002728575939037L;
			private static ImageIcon sLoadingIcon;

			private final JLabel mLabel;
			private final TabButton mTabButton;

			ButtonTabComponent(Tab tab) {
				super(new FlowLayout(FlowLayout.LEFT, 0, 0));
				setOpaque(false);
				mLabel = new JLabel(tab.getName());
				mLabel.setName("tabTitle:" + tab.getName());
				mLabel.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 5));
				add(mLabel);
				mTabButton = new TabButton();
				mTabButton.setName("close:" + tab.getName());
				add(mTabButton);
				setBorder(BorderFactory.createEmptyBorder(2, 0, 0, 0));
			}

			JButton getTabButton() {
				return mTabButton;
			}

			JLabel getLabel() {
				return mLabel;
			}

			private static synchronized ImageIcon loadingIcon() {
				if (sLoadingIcon == null) {
					ImageIcon icon = Icons.load("ajax-loader.gif");
					if (icon != null) {
						Image scaled = icon.getImage().getScaledInstance(15, 15, Image.SCALE_DEFAULT);
						sLoadingIcon = new ImageIcon(scaled);
					}
				}
				return sLoadingIcon;
			}

			public void enableLoadingIcon() {
				mLabel.setIcon(loadingIcon());
			}

			public void disableLoadingIcon() {
				mLabel.setIcon(null);
			}

			void setFailed(boolean failed) {
				mLabel.setForeground(failed ? Color.RED : null);
				mLabel.setToolTipText(failed ? "This table could not be created" : null);
			}

			private static class TabButton extends JButton {

				private static final long serialVersionUID = 5107206656315177278L;

				TabButton() {
					int size = 17;
					setPreferredSize(new Dimension(size, size));
					setToolTipText("close this tab");
					setUI(new BasicButtonUI());
					setContentAreaFilled(false);
					setFocusable(false);
					setBorder(BorderFactory.createEtchedBorder());
					setBorderPainted(false);
					addMouseListener(ROLLOVER);
					setRolloverEnabled(true);
				}

				@Override
				protected void paintComponent(Graphics g) {
					super.paintComponent(g);
					Graphics2D g2 = (Graphics2D) g.create();
					if (getModel().isPressed()) {
						g2.translate(1, 1);
					}
					g2.setStroke(new BasicStroke(2));
					g2.setColor(getModel().isRollover() ? Color.MAGENTA : Color.BLACK);
					int delta = 6;
					g2.drawLine(delta, delta, getWidth() - delta - 1, getHeight() - delta - 1);
					g2.drawLine(getWidth() - delta - 1, delta, delta, getHeight() - delta - 1);
					g2.dispose();
				}

				private static final MouseAdapter ROLLOVER = new MouseAdapter() {
					@Override
					public void mouseEntered(MouseEvent e) {
						if (e.getComponent() instanceof AbstractButton) {
							((AbstractButton) e.getComponent()).setBorderPainted(true);
						}
					}

					@Override
					public void mouseExited(MouseEvent e) {
						if (e.getComponent() instanceof AbstractButton) {
							((AbstractButton) e.getComponent()).setBorderPainted(false);
						}
					}
				};
			}
		}
	}

	/** Header names of a table's columns, in view order. */
	static String[] headerNames(JTable table) {
		TableColumnModel columns = table.getColumnModel();
		String[] names = new String[columns.getColumnCount()];
		for (int i = 0; i < names.length; i++) {
			names[i] = String.valueOf(columns.getColumn(i).getHeaderValue());
		}
		return names;
	}
}
