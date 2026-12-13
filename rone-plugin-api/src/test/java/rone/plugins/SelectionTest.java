package rone.plugins;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

class SelectionTest {

	private static Selection twoByThree() {
		List<Object[]> rows = new ArrayList<>();
		rows.add(new Object[] { "TP53", "1" });
		rows.add(new Object[] { "BRCA1", null });
		rows.add(new Object[] { "EGFR", "3" });
		return new Selection(new String[] { "Gene", "Score" }, rows);
	}

	@Test
	void reportsSize() {
		Selection selection = twoByThree();
		assertThat(selection.numRows()).isEqualTo(3);
		assertThat(selection.numCols()).isEqualTo(2);
		assertThat(selection.isEmpty()).isFalse();
		assertThat(selection.getColumns()).containsExactly("Gene", "Score");
	}

	@Test
	void flattensRowByRowAndTurnsNullIntoEmptyText() {
		assertThat(twoByThree().toStringArray()).containsExactly("TP53", "1", "BRCA1", "", "EGFR", "3");
	}

	@Test
	void objectArrayKeepsNulls() {
		assertThat(twoByThree().toObjectArray()).containsExactly("TP53", "1", "BRCA1", null, "EGFR", "3");
	}

	@Test
	void getColumnReturnsOneColumn() {
		assertThat(twoByThree().getColumn(0)).containsExactly("TP53", "BRCA1", "EGFR");
	}

	@Test
	void getCell() {
		assertThat(twoByThree().getCell(2, 0)).isEqualTo("EGFR");
		assertThat(twoByThree().getCell(1, 1)).isNull();
	}

	@Test
	void getRowsClipsToTheSelection() {
		Selection selection = twoByThree();
		assertThat(selection.getRows(0, 2)).hasSize(2);
		assertThat(selection.getRows(1, 100)).hasSize(2);
		assertThat(selection.getRows(-5, 1)).hasSize(1);
		assertThat(selection.getRows(3, 10)).isEmpty();
		assertThat(selection.getRows(2, 1)).isEmpty();
	}

	@Test
	void nullArgumentsGiveAnEmptySelection() {
		Selection selection = new Selection(null, null);
		assertThat(selection.isEmpty()).isTrue();
		assertThat(selection.numCols()).isZero();
		assertThat(selection.toStringArray()).isEmpty();
	}

	@Test
	void columnsAreCopied() {
		String[] columns = { "A" };
		Selection selection = new Selection(columns, new ArrayList<>());
		columns[0] = "changed";
		assertThat(selection.getColumns()).containsExactly("A");
		selection.getColumns()[0] = "changed";
		assertThat(selection.getColumns()).containsExactly("A");
	}

	@Test
	void outOfRangeCellThrows() {
		assertThatThrownBy(() -> twoByThree().getCell(5, 0)).isInstanceOf(IndexOutOfBoundsException.class);
	}
}
