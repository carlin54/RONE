package rone.ui;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.swing.data.TableCell.row;
import static org.awaitility.Awaitility.await;

import java.awt.event.KeyEvent;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;

import javax.swing.JMenu;
import javax.swing.JMenuItem;

import org.assertj.swing.core.KeyPressInfo;
import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.JFileChooserFixture;
import org.assertj.swing.fixture.JOptionPaneFixture;
import org.assertj.swing.fixture.JTableFixture;
import org.junit.jupiter.api.Test;

import rone.filemanager.FileManager.ImportFormat;
import rone.plugins.Search;
import rone.plugins.SearchExtension;
import rone.plugins.Selection;

/** Drives the real main window the way a user would: menus, dialogs, mouse and keyboard. */
class MainWindowUiTest extends UiTestBase {

	private DatabaseTabbedPane.Tab load(String sample) throws Exception {
		File f = sample(sample);
		DatabaseTabbedPane.Tab tab = GuiActionRunner.execute(() -> app.importFile(f, ImportFormat.CSV));
		assertThat(tab).isNotNull();
		assertThat(tab.awaitReady(10, TimeUnit.SECONDS)).isTrue();
		robot.waitForIdle();
		return tab;
	}

	private List<String> column(JTableFixture table, int column) {
		String[][] contents = table.contents();
		List<String> values = new ArrayList<>();
		for (String[] r : contents) {
			values.add(r[column]);
		}
		return values;
	}

	private JFileChooserFixture chooser(String name) {
		return org.assertj.swing.finder.JFileChooserFinder.findFileChooser(name).withTimeout(10000).using(robot);
	}

	private DatabaseTabbedPane.Tab tab(String name) {
		return GuiActionRunner.execute(() -> app.getTabbedPane().getTab(name));
	}

	// ---------------------------------------------------------------- import

	@Test
	void importCsvThroughTheMenu() throws Exception {
		File f = sample("expression.csv");
		window.menuItem("menuFile").click();
		window.menuItem("menuImport").click();
		window.menuItem("menuImportFromFile").click();
		JFileChooserFixture chooser = chooser("importFileChooser");
		chooser.selectFile(f);
		chooser.approve();
		JOptionPaneFixture format = window.optionPane();
		format.requireTitle("File Type");
		format.comboBox().requireSelection("CSV");
		format.okButton().click();

		JTableFixture table = window.table("table:expression.csv");
		table.requireRowCount(5).requireColumnCount(3);
		assertThat(table.target().getColumnName(0)).isEqualTo("Gene");
		assertThat(column(table, 0)).containsExactly("TP53", "EGFR", "BRCA1", "MYC", "KRAS");
		window.label("tabTitle:expression.csv").requireText("expression.csv");
	}

	/** Regression: cancelling the file chooser threw a NullPointerException. */
	@Test
	void cancellingTheImportChooserDoesNothing() {
		window.menuItem("menuFile").click();
		window.menuItem("menuImport").click();
		window.menuItem("menuImportFromFile").click();
		chooser("importFileChooser").cancel();
		robot.waitForIdle();
		assertThat(app.getTabbedPane().getTabs()).isEmpty();
		assertThat(robot.finder().findAll(c -> c instanceof javax.swing.JDialog && c.isShowing())).isEmpty();
	}

	/** Regression: cancelling the format question threw a NullPointerException. */
	@Test
	void cancellingTheFormatQuestionDoesNothing() throws Exception {
		File f = sample("expression.csv");
		window.menuItem("menuFile").click();
		window.menuItem("menuImport").click();
		window.menuItem("menuImportFromFile").click();
		JFileChooserFixture chooser = chooser("importFileChooser");
		chooser.selectFile(f);
		chooser.approve();
		window.optionPane().cancelButton().click();
		robot.waitForIdle();
		assertThat(app.getTabbedPane().getTabs()).isEmpty();
	}

	@Test
	void tabDelimitedImport() throws Exception {
		File f = file("genes.tsv", "Gene\tNote\nTP53\tguardian, of the genome\n");
		DatabaseTabbedPane.Tab tab = GuiActionRunner.execute(() -> app.importFile(f, ImportFormat.TAB_DELIMITED));
		tab.awaitReady(10, TimeUnit.SECONDS);
		JTableFixture table = window.table("table:genes.tsv");
		table.requireContents(new String[][] { { "TP53", "guardian, of the genome" } });
	}

	@Test
	void importingTheSameFileTwiceGivesTwoTabs() throws Exception {
		load("expression.csv");
		File again = home.resolve("expression.csv").toFile();
		DatabaseTabbedPane.Tab second = GuiActionRunner.execute(() -> app.importFile(again, ImportFormat.CSV));
		second.awaitReady(10, TimeUnit.SECONDS);
		assertThat(GuiActionRunner.execute(() -> app.getTabbedPane().getTabCount())).isEqualTo(2);
		assertThat(second.getName()).isNotEqualTo("expression.csv");
	}

	@Test
	void importingAnEmptyFileShowsAnError() throws Exception {
		File f = file("empty.csv", "");
		GuiActionRunner.execute(() -> {
			javax.swing.SwingUtilities.invokeLater(() -> app.importFile(f, ImportFormat.CSV));
			return null;
		});
		JOptionPaneFixture error = window.optionPane();
		error.requireErrorMessage().requireMessage("empty.csv is empty.");
		error.okButton().click();
		assertThat(app.getTabbedPane().getTabs()).isEmpty();
	}

	// ---------------------------------------------------------------- table behaviour

	/** Regression: cells could be edited although the data is read-only. */
	@Test
	void cellsCannotBeEdited() throws Exception {
		load("expression.csv");
		JTableFixture table = window.table("table:expression.csv");
		table.cell(row(0).column(0)).doubleClick();
		table.pressAndReleaseKeys(KeyEvent.VK_X);
		robot.waitForIdle();
		assertThat(table.target().isEditing()).isFalse();
		table.requireCellValue(row(0).column(0), "TP53");
	}

	/** Regression: the first sort used to be descending although the manual says ascending. */
	@Test
	void sortFromTheHeaderMenu() throws Exception {
		load("expression.csv");
		JTableFixture table = window.table("table:expression.csv");

		table.tableHeader().showPopupMenuAt(1).menuItem("sort:Sort by Log2FC").click();
		assertThat(column(table, 1)).containsExactly("-1.8", "-0.9", "0.4", "2.4", "3.1");

		table.tableHeader().showPopupMenuAt(1).menuItem("sort:Log2FC (↑)").click();
		assertThat(column(table, 1)).containsExactly("3.1", "2.4", "0.4", "-0.9", "-1.8");

		table.tableHeader().showPopupMenuAt(1).menuItem("sort:Clear").click();
		assertThat(column(table, 0)).containsExactly("TP53", "EGFR", "BRCA1", "MYC", "KRAS");
	}

	@Test
	void sortByTwoColumns() throws Exception {
		File f = file("two.csv", "Group,Score\nb,2\na,10\nb,1\na,9\n");
		GuiActionRunner.execute(() -> app.importFile(f, ImportFormat.CSV)).awaitReady(10, TimeUnit.SECONDS);
		JTableFixture table = window.table("table:two.csv");
		table.tableHeader().showPopupMenuAt(0).menuItem("sort:Sort by Group").click();
		table.tableHeader().showPopupMenuAt(1).menuItem("sort:Order by Score").click();
		table.requireContents(new String[][] { { "a", "9" }, { "a", "10" }, { "b", "1" }, { "b", "2" } });
	}

	/** Regression: the selected-column headers did not match the selected columns. */
	@Test
	void headerClickSelectsColumnsAndCtrlClickAddsMore() throws Exception {
		DatabaseTabbedPane.Tab tab = load("expression.csv");
		JTableFixture table = window.table("table:expression.csv");
		table.tableHeader().clickColumn(2);
		assertThat(GuiActionRunner.execute(tab::getSelectedColumnIdentifers)).containsExactly("PValue");
		table.tableHeader().clickColumn(0, org.assertj.swing.core.MouseClickInfo.leftButton().times(1));
		robot.pressKey(KeyEvent.VK_CONTROL);
		try {
			table.tableHeader().clickColumn(2);
		} finally {
			robot.releaseKey(KeyEvent.VK_CONTROL);
		}
		assertThat(GuiActionRunner.execute(tab::getSelectedColumnIdentifers)).containsExactly("Gene", "PValue");
		assertThat(GuiActionRunner.execute(tab::getSelectedRows)).hasSize(5)
				.first().satisfies(r -> assertThat(r).containsExactly("TP53", "0.0004"));
	}

	@Test
	void selectCellsWithTheMouse() throws Exception {
		DatabaseTabbedPane.Tab tab = load("expression.csv");
		JTableFixture table = window.table("table:expression.csv");
		table.selectCells(row(1).column(0), row(3).column(0));
		assertThat(GuiActionRunner.execute(tab::hasSelection)).isTrue();
		assertThat(GuiActionRunner.execute(() -> app.getTabbedPane().getSelection().toStringArray()))
				.contains("EGFR", "MYC");
	}

	@Test
	void closeButtonRemovesTabAndTable() throws Exception {
		load("expression.csv");
		load("pathways.csv");
		int tablesBefore = database.getTableCount();
		window.button("close:expression.csv").click();
		robot.waitForIdle();
		assertThat(GuiActionRunner.execute(() -> app.getTabbedPane().getTabCount())).isEqualTo(1);
		assertThat(database.getTableCount()).isEqualTo(tablesBefore - 1);
		window.label("tabTitle:pathways.csv").requireVisible();
	}

	// ---------------------------------------------------------------- export

	@Test
	void exportWithNoTableShowsAnError() {
		window.menuItem("menuFile").click();
		window.menuItem("menuExport").click();
		window.menuItem("menuExportToFile").click();
		JOptionPaneFixture error = window.optionPane();
		error.requireErrorMessage().requireMessage("No table to export data from.");
		error.okButton().click();
	}

	/** Regression: export dropped the second-to-last column. */
	@Test
	void exportWholeTableInSortedOrder() throws Exception {
		load("expression.csv");
		JTableFixture table = window.table("table:expression.csv");
		table.tableHeader().showPopupMenuAt(0).menuItem("sort:Sort by Gene").click();
		window.menuItem("menuFile").click();
		window.menuItem("menuExport").click();
		window.menuItem("menuExportToFile").click();
		JFileChooserFixture chooser = chooser("exportFileChooser");
		chooser.setCurrentDirectory(home.toFile());
		chooser.fileNameTextBox().setText("out");
		chooser.approve();
		File out = home.resolve("out.csv").toFile();
		await().atMost(Duration.ofSeconds(5)).until(out::exists);
		assertThat(Files.readAllLines(out.toPath())).containsExactly(
				"Gene,Log2FC,PValue", "BRCA1,-0.9,0.03", "EGFR,2.4,0.00002", "KRAS,0.4,0.2", "MYC,3.1,0.000001",
				"TP53,-1.8,0.0004");
	}

	@Test
	void exportSelectedColumnOnly() throws Exception {
		DatabaseTabbedPane.Tab tab = load("expression.csv");
		window.table("table:expression.csv").tableHeader().clickColumn(0);
		File out = home.resolve("genes.csv").toFile();
		assertThat(GuiActionRunner.execute(() -> app.exportTab(tab, out))).isTrue();
		assertThat(Files.readAllLines(out.toPath())).containsExactly("Gene", "TP53", "EGFR", "BRCA1", "MYC", "KRAS");
	}

	@Test
	void exportAsksBeforeReplacingAFile() throws Exception {
		load("expression.csv");
		File existing = file("keep.csv", "do not overwrite");
		window.menuItem("menuFile").click();
		window.menuItem("menuExport").click();
		window.menuItem("menuExportToFile").click();
		JFileChooserFixture chooser = chooser("exportFileChooser");
		chooser.selectFile(existing);
		chooser.approve();
		JOptionPaneFixture question = window.optionPane();
		question.requireWarningMessage();
		question.noButton().click();
		robot.waitForIdle();
		assertThat(Files.readString(existing.toPath())).isEqualTo("do not overwrite");
	}

	@Test
	void exportSelectionToANewTab() throws Exception {
		load("expression.csv");
		window.table("table:expression.csv").tableHeader().clickColumn(0);
		window.menuItem("menuFile").click();
		window.menuItem("menuExport").click();
		window.menuItem("menuExportToTable").click();
		JOptionPaneFixture name = window.optionPane();
		name.textBox().enterText("Genes only");
		name.okButton().click();
		await().atMost(Duration.ofSeconds(10)).until(() -> tab("Genes only") != null);
		tab("Genes only").awaitReady(10, TimeUnit.SECONDS);
		robot.waitForIdle();
		JTableFixture table = window.table("table:Genes only");
		table.requireColumnCount(1).requireRowCount(5);
		assertThat(table.target().getColumnName(0)).isEqualTo("Gene");
	}

	@Test
	void exportToTableNeedsASelection() throws Exception {
		load("expression.csv");
		window.menuItem("menuFile").click();
		window.menuItem("menuExport").click();
		window.menuItem("menuExportToTable").click();
		window.optionPane().requireErrorMessage().okButton().click();
	}

	@Test
	void exportToGarudaNeedsData() {
		window.menuItem("menuFile").click();
		window.menuItem("menuExport").click();
		window.menuItem("menuExportToGaruda").click();
		window.menuItem("menuGaruda:GENELIST_TXT").click();
		window.optionPane().requireInformationMessage().requireMessage("There is no data in the table.").okButton().click();
	}

	@Test
	void exportToGarudaWithoutGarudaRunningExplainsWhy() throws Exception {
		org.junit.jupiter.api.Assumptions.assumeTrue(rone.garuda.FakeGarudaCore.portIsFree(), "port 9000 in use");
		load("expression.csv");
		window.table("table:expression.csv").tableHeader().clickColumn(0);
		window.menuItem("menuFile").click();
		window.menuItem("menuExport").click();
		window.menuItem("menuExportToGaruda").click();
		window.menuItem("menuGaruda:GENELIST_TXT").click();
		JOptionPaneFixture error = window.optionPane();
		error.requireTitle("Connection Error").requireErrorMessage();
		error.okButton().click();
	}

	// ---------------------------------------------------------------- errors

	@Test
	void errorDialogShowsMessageAndDetails() {
		MainWindow.showError(new IOException("disk on fire", new IllegalStateException("root cause")));
		org.assertj.swing.fixture.FrameFixture dialog = org.assertj.swing.finder.WindowFinder
				.findFrame("errorDialog").withTimeout(5000).using(robot);
		dialog.requireVisible();
		assertThat(dialog.label("errorMessage").text()).contains("disk on fire");
		dialog.button("errorDetails").click();
		assertThat(dialog.textBox("errorStackTrace").text()).contains("root cause");
		dialog.textBox("errorStackTrace").requireNotEditable();
		dialog.button("errorClose").click();
		robot.waitForIdle();
		assertThat(dialog.target().isShowing()).isFalse();
	}

	// ---------------------------------------------------------------- plugins

	/** A plugin like the Reactome one, but answering from memory. */
	static final class FakeLookupExtension extends SearchExtension {
		final List<List<Object>> batches = new java.util.concurrent.CopyOnWriteArrayList<>();

		@Override
		public JMenu getMenu() {
			JMenu menu = new JMenu("Fake Lookup");
			menu.setName("plugin:fake");
			JMenuItem item = new JMenuItem("Look up genes");
			item.setName("plugin:fake:lookup");
			item.addActionListener(e -> {
				Selection selection = getCallback().getSelection();
				Search search = new Search("Lookup", new String[] { "Gene", "Length" }) {
					@Override
					public ArrayList<Object[]> getSearchResults(Object[] genes) {
						batches.add(Arrays.asList(genes));
						ArrayList<Object[]> results = new ArrayList<>();
						for (Object gene : genes) {
							results.add(new Object[] { gene, String.valueOf(gene.toString().length()) });
						}
						return results;
					}
				};
				search.setSearchSize(2);
				search.setThreadPoolSize(2);
				search.setUniqueSearchRequests(selection.toObjectArray());
				getCallback().startSearch(search);
			});
			menu.add(item);
			return menu;
		}
	}

	@Test
	void pluginMenuRunsASearchInBatches() throws Exception {
		FakeLookupExtension plugin = new FakeLookupExtension();
		GuiActionRunner.execute(() -> app.addSearchExtension(plugin));
		load("expression.csv");
		window.table("table:expression.csv").tableHeader().clickColumn(0);

		window.menuItem("menuPlugins").click();
		window.menuItem("plugin:fake").click();
		window.menuItem("plugin:fake:lookup").click();

		await().atMost(Duration.ofSeconds(10)).until(() -> tab("Lookup") != null);
		DatabaseTabbedPane.Tab lookup = tab("Lookup");
		assertThat(lookup.awaitReady(10, TimeUnit.SECONDS)).isTrue();
		robot.waitForIdle();
		JTableFixture table = window.table("table:Lookup");
		table.requireRowCount(5);
		assertThat(column(table, 0)).containsExactlyInAnyOrder("TP53", "EGFR", "BRCA1", "MYC", "KRAS");
		assertThat(plugin.batches).hasSize(3).allSatisfy(b -> assertThat(b.size()).isLessThanOrEqualTo(2));
		assertThat(GuiActionRunner.execute(() -> ((JMenu) window.menuItem("menuPlugins").target()).getMenuComponentCount())).isEqualTo(1);
	}
}
