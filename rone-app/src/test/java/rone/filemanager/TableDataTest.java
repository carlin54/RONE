package rone.filemanager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

class TableDataTest {

	@Test
	void rectangularPadsShortRows() {
		TableData table = TableData.rectangular(new String[] { "A", "B" },
				List.of(new Object[] { "1" }, new Object[] { "1", "2" }));
		assertThat(table.getColumnCount()).isEqualTo(2);
		assertThat(table.getRows().get(0)).containsExactly("1", null);
	}

	@Test
	void rectangularWidensForLongRows() {
		TableData table = TableData.rectangular(new String[] { "A" }, List.<Object[]>of(new Object[] { "1", "2", "3" }));
		assertThat(table.getHeaders()).containsExactly("A", "Column 2", "Column 3");
	}

	@Test
	void blankHeadersAreNamedAndOthersTrimmed() {
		TableData table = TableData.rectangular(new String[] { " Gene ", "", null, "  " }, List.of());
		assertThat(table.getHeaders()).containsExactly("Gene", "Column 2", "Column 3", "Column 4");
	}

	@Test
	void noHeaders() {
		TableData table = TableData.rectangular(null, List.<Object[]>of(new Object[] { "x", "y" }));
		assertThat(table.getHeaders()).containsExactly("Column 1", "Column 2");
	}

	@Test
	void emptyEverything() {
		TableData table = TableData.rectangular(null, List.of());
		assertThat(table.getColumnCount()).isZero();
		assertThat(table.getRowCount()).isZero();
	}

	@Test
	void defensiveCopies() {
		String[] headers = { "A" };
		List<Object[]> rows = new ArrayList<>();
		rows.add(new Object[] { "1" });
		TableData table = new TableData(headers, rows);
		headers[0] = "changed";
		rows.clear();
		assertThat(table.getHeaders()).containsExactly("A");
		assertThat(table.getRowCount()).isEqualTo(1);
		table.getRows().clear();
		assertThat(table.getRowCount()).isEqualTo(1);
		assertThat(table.toString()).contains("A").contains("rows=1");
	}

	@Test
	void nullsAreRejected() {
		assertThatThrownBy(() -> new TableData(null, List.of())).isInstanceOf(NullPointerException.class);
		assertThatThrownBy(() -> new TableData(new String[0], null)).isInstanceOf(NullPointerException.class);
	}
}
