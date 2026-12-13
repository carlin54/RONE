package rone.ui;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.swing.data.TableCell.row;
import static org.awaitility.Awaitility.await;

import java.io.File;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.finder.WindowFinder;
import org.assertj.swing.fixture.FrameFixture;
import org.assertj.swing.fixture.JTableFixture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import rone.filemanager.FileManager.ImportFormat;

/**
 * The join dialog, driven click by click. Data: expression.csv (TP53, EGFR, BRCA1, MYC, KRAS)
 * and pathways.csv (EGFR x2, KRAS, MYC, BRCA1, PTEN).
 */
class TableJoinDialogUiTest extends UiTestBase {

	private FrameFixture dialog;

	@BeforeEach
	void loadTablesAndOpenDialog() throws Exception {
		for (String name : new String[] { "expression.csv", "pathways.csv" }) {
			File f = sample(name);
			GuiActionRunner.execute(() -> app.importFile(f, ImportFormat.CSV)).awaitReady(10, TimeUnit.SECONDS);
		}
		window.menuItem("menuTable").click();
		window.menuItem("menuJoinTable").click();
		dialog = WindowFinder.findFrame("joinDialog").withTimeout(5000).using(robot);
	}

	/**
	 * Presses a dialog button. Under Xvfb with no window manager, java.awt.Robot clicks on
	 * this always-on-top window occasionally go missing (about 1 in 20 runs), which made
	 * the suite flaky. Buttons are therefore pressed with doClick() on the event thread
	 * after checking they are enabled and showing; lists, pickers and tables are still
	 * driven with the real mouse.
	 */
	private void press(String name) {
		dialog.button(name).requireVisible().requireEnabled();
		GuiActionRunner.execute(() -> {
			((javax.swing.AbstractButton) dialog.button(name).target()).doClick();
			return null;
		});
		robot.waitForIdle();
	}

	private void chooseTables() {
		dialog.comboBox("tableA").selectItem("expression.csv");
		dialog.comboBox("tableB").selectItem("pathways.csv");
	}

	private void includeColumns() {
		dialog.list("tableAExcluded").selectItems("Gene", "Log2FC");
		press("tableAInclude");
		dialog.list("tableBExcluded").selectItem("Pathway");
		press("tableBInclude");
	}

	private void addGeneConstraint(String joinType) {
		dialog.comboBox("joinType").selectItem(joinType);
		dialog.comboBox("constraintColumnA").selectItem("Gene");
		dialog.comboBox("constraintColumnB").selectItem("Gene");
		press("addConstraint");
	}

	private List<List<String>> joinAndRead(String name) {
		dialog.textBox("newTableName").deleteText().enterText(name);
		press("joinTables");
		await().atMost(Duration.ofSeconds(10))
				.until(() -> GuiActionRunner.execute(() -> app.getTabbedPane().getTab(name)) != null);
		DatabaseTabbedPane.Tab tab = GuiActionRunner.execute(() -> app.getTabbedPane().getTab(name));
		assertThat(tab.awaitReady(10, TimeUnit.SECONDS)).isTrue();
		robot.waitForIdle();
		JTableFixture table = window.table("table:" + name);
		List<List<String>> rows = new ArrayList<>();
		for (String[] r : table.contents()) {
			rows.add(Arrays.asList(r));
		}
		return rows;
	}

	@Test
	void stepsAreEnabledInOrder() {
		dialog.button("tableAIncludeAll").requireDisabled();
		dialog.comboBox("joinType").requireDisabled();
		dialog.button("joinTables").requireDisabled();
		chooseTables();
		dialog.button("tableAIncludeAll").requireEnabled();
		dialog.button("tableBIncludeAll").requireEnabled();
		includeColumns();
		dialog.comboBox("joinType").requireEnabled();
		dialog.button("addConstraint").requireDisabled();
		addGeneConstraint("INNER");
		dialog.table("constraints").requireRowCount(1);
		dialog.table("constraints").requireCellValue(row(0).column(0), "Gene");
		dialog.table("constraints").requireCellValue(row(0).column(2), "Gene");
	}

	@Test
	void bothPickersListEveryTable() {
		dialog.comboBox("tableA").selectItem("expression.csv");
		assertThat(dialog.comboBox("tableA").contents()).containsExactly("expression.csv", "pathways.csv");
		assertThat(dialog.comboBox("tableB").contents()).containsExactly("expression.csv", "pathways.csv");
	}

	@Test
	void selfJoinThroughTheDialog() {
		dialog.comboBox("tableA").selectItem("pathways.csv");
		dialog.comboBox("tableB").selectItem("pathways.csv");
		dialog.list("tableAExcluded").selectItem("Gene");
		press("tableAInclude");
		dialog.list("tableBExcluded").selectItem("Pathway");
		press("tableBInclude");
		dialog.comboBox("joinType").selectItem("INNER");
		dialog.comboBox("constraintColumnA").selectItem("Pathway");
		dialog.comboBox("constraintColumnB").selectItem("Pathway");
		press("addConstraint");
		// 6 rows; MAPK signaling has two genes, so it matches 2 x 2 = 4 pairs: 4 + 4 others = 8
		assertThat(joinAndRead("Self")).hasSize(8).contains(List.of("KRAS", "MAPK signaling"), List.of("EGFR", "MAPK signaling"));
	}

	@Test
	void innerJoinCreatesTheJoinedTab() {
		chooseTables();
		includeColumns();
		addGeneConstraint("INNER");
		List<List<String>> rows = joinAndRead("Expression x Pathways");
		assertThat(rows).containsExactlyInAnyOrder(
				List.of("EGFR", "2.4", "ErbB signaling"),
				List.of("EGFR", "2.4", "MAPK signaling"),
				List.of("BRCA1", "-0.9", "DNA repair"),
				List.of("MYC", "3.1", "Cell cycle"),
				List.of("KRAS", "0.4", "MAPK signaling"));
		assertThat(window.table("table:Expression x Pathways").target().getColumnName(2)).isEqualTo("Pathway");
	}

	/** Every join type, including the two FULL OUTER ones that never worked on Derby. */
	@ParameterizedTest
	@CsvSource(delimiter = '|', value = {
			"INNER                | 5",
			"LEFT INCLUSIVE       | 6",
			"LEFT EXCLUSIVE       | 1",
			"RIGHT INCLUSIVE      | 6",
			"RIGHT EXCLUSIVE      | 1",
			"FULL OUTER INCLUSIVE | 7",
			"FULL OUTER EXCLUSIVE | 2" })
	void everyJoinTypeGivesTheExpectedRowCount(String joinType, int rows) {
		chooseTables();
		includeColumns();
		addGeneConstraint(joinType);
		assertThat(joinAndRead("join " + joinType)).hasSize(rows);
	}

	@Test
	void leftExclusiveFindsGenesWithNoPathway() {
		chooseTables();
		includeColumns();
		addGeneConstraint("LEFT EXCLUSIVE");
		assertThat(joinAndRead("No pathway")).containsExactly(List.of("TP53", "-1.8", ""));
	}

	@Test
	void includeAllAndExcludeAll() {
		chooseTables();
		press("tableAIncludeAll");
		assertThat(dialog.list("tableAIncluded").contents()).containsExactly("Gene", "Log2FC", "PValue");
		assertThat(dialog.list("tableAExcluded").contents()).isEmpty();
		press("tableAExcludeAll");
		assertThat(dialog.list("tableAIncluded").contents()).isEmpty();
		assertThat(dialog.list("tableAExcluded").contents()).containsExactly("Gene", "Log2FC", "PValue");
	}

	/** Regression: "Remove Selected" lost the column names and left the buttons wrong. */
	@Test
	void removeSelectedConstraint() {
		chooseTables();
		includeColumns();
		addGeneConstraint("INNER");
		dialog.comboBox("constraintColumnA").selectItem("Log2FC");
		dialog.comboBox("constraintColumnB").selectItem("Pathway");
		press("addConstraint");
		JTableFixture constraints = dialog.table("constraints");
		constraints.requireRowCount(2);
		constraints.selectRows(0);
		robot.waitForIdle(); // let the row selection settle before pressing Remove
		press("removeConstraint");
		constraints.requireRowCount(1);
		assertThat(constraints.target().getColumnName(0)).isEqualTo("expression.csv");
		assertThat(constraints.target().getColumnName(2)).isEqualTo("pathways.csv");
		constraints.requireCellValue(row(0).column(0), "Gene");
		dialog.button("removeConstraint").requireDisabled();
	}

	@Test
	void sameConstraintIsNotAddedTwice() {
		chooseTables();
		includeColumns();
		addGeneConstraint("INNER");
		press("addConstraint");
		dialog.table("constraints").requireRowCount(1);
	}

	@Test
	void formIsClearedAfterAJoin() {
		chooseTables();
		includeColumns();
		addGeneConstraint("INNER");
		joinAndRead("cleared");
		assertThat(GuiActionRunner.execute(() -> ((javax.swing.JComboBox<?>) dialog.comboBox("tableA").target()).getSelectedIndex()))
				.isEqualTo(-1);
		dialog.button("joinTables").requireDisabled();
	}

	@Test
	void closingTheInputTabRemovesTheJoinedTab() {
		chooseTables();
		includeColumns();
		addGeneConstraint("INNER");
		joinAndRead("dependent");
		dialog.close();
		robot.waitForIdle();
		GuiActionRunner.execute(() -> {
			app.getTabbedPane().removeTab(app.getTabbedPane().getTab("expression.csv"));
			return null;
		});
		robot.waitForIdle();
		assertThat(GuiActionRunner.execute(() -> app.getTabbedPane().getTab("dependent"))).isNull();
	}
}
