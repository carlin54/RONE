package rone.ui;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

class CellComparatorTest {

	private static List<Object> sorted(Object... cells) {
		List<Object> list = new ArrayList<>(Arrays.asList(cells));
		list.sort(CellComparator.INSTANCE);
		return list;
	}

	@Test
	void numbersSortByValueNotText() {
		assertThat(sorted("10", "9", "100", "-1", "2.5")).containsExactly("-1", "2.5", "9", "10", "100");
	}

	@Test
	void scientificNotation() {
		assertThat(sorted("1e-3", "0.01", "1E2")).containsExactly("1e-3", "0.01", "1E2");
	}

	@Test
	void textIgnoresCase() {
		assertThat(sorted("beta", "Alpha", "gamma")).containsExactly("Alpha", "beta", "gamma");
	}

	@Test
	void caseTieIsStable() {
		assertThat(sorted("a", "A")).containsExactly("A", "a");
	}

	@Test
	void numbersBeforeTextAndEmptiesLast() {
		assertThat(sorted("EGFR", "", null, "3", "  ", "TP53", "1"))
				.containsExactly("1", "3", "EGFR", "TP53", "", null, "  ");
	}

	@Test
	void equalNumbersWrittenDifferently() {
		assertThat(CellComparator.INSTANCE.compare("1.0", "1")).isNotZero();
		assertThat(CellComparator.INSTANCE.compare("1", "1")).isZero();
	}

	@Test
	void nonStringCells() {
		assertThat(sorted(10, 2, "3")).containsExactly(2, "3", 10);
	}

	@Test
	void isConsistentAndAntisymmetric() {
		Object[] cells = { "1", "x", "", null, "X", "-2", "1.0", "a1", "1a" };
		for (Object a : cells) {
			for (Object b : cells) {
				assertThat(Integer.signum(CellComparator.INSTANCE.compare(a, b)))
						.as("%s vs %s", a, b)
						.isEqualTo(-Integer.signum(CellComparator.INSTANCE.compare(b, a)));
			}
		}
	}

	@Test
	void parseNumber() {
		assertThat(CellComparator.parseNumber("12")).isEqualTo(new BigDecimal("12"));
		assertThat(CellComparator.parseNumber("+1.5")).isEqualTo(new BigDecimal("1.5"));
		assertThat(CellComparator.parseNumber(".5")).isEqualTo(new BigDecimal(".5"));
		assertThat(CellComparator.parseNumber("1a")).isNull();
		assertThat(CellComparator.parseNumber("NaN")).isNull();
		assertThat(CellComparator.parseNumber("Infinity")).isNull();
		assertThat(CellComparator.parseNumber("-")).isNull();
	}
}
