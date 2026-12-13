package rone.filemanager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import rone.filemanager.Database.Join;
import rone.filemanager.Database.Table;

class DatabaseTest {

	private Database db;

	@BeforeEach
	void open() throws SQLException {
		db = Database.createInMemory();
	}

	@AfterEach
	void close() throws SQLException {
		db.close();
	}

	private static List<Object[]> rows(Object[]... rows) {
		return new ArrayList<>(Arrays.asList(rows));
	}

	private static List<List<Object>> asLists(List<Object[]> rows) {
		List<List<Object>> result = new ArrayList<>();
		for (Object[] row : rows) {
			result.add(Arrays.asList(row));
		}
		return result;
	}

	private static List<Object> row(Object... cells) {
		return Arrays.asList(cells);
	}

	@Nested
	class Names {

		@ParameterizedTest
		@CsvSource(delimiter = '|', nullValues = "NULL", value = {
				"Gene|Gene",
				"Gene Symbol|Gene_Symbol",
				"MA Score (%)|MA_Score",
				"Gene1|Gene1",
				"123.csv|T_123_csv",
				"__x__|x",
				"''|T",
				"NULL|T",
				"(%)|T",
				"SHOE.csv|SHOE_csv",
				"α-synuclein|synuclein",
				"a\"b|a_b" })
		void makeNameSafe(String input, String expected) {
			assertThat(Database.makeNameSafe(input)).isEqualTo(expected);
		}

		@Test
		void quote() {
			assertThat(Database.quote("Gene")).isEqualTo("\"Gene\"");
			assertThat(Database.quote("a\"b")).isEqualTo("\"a\"\"b\"");
		}

		@Test
		void columnsAreMadeUniqueIgnoringCase() {
			assertThat(Database.makeColumnIdentifiersUnique(new String[] { "a", "A", "b", "a", "a_2" }))
					.containsExactly("a", "A_2", "b", "a_3", "a_2_2");
		}

		@Test
		void uniqueColumnsUnchanged() {
			assertThat(Database.makeColumnIdentifiersUnique(new String[] { "x", "y", "z" })).containsExactly("x", "y", "z");
		}

		@Test
		void safeColumnIdentifiersAreQuotedAndUnique() {
			assertThat(Database.makeColumnIdentifiersSafe(new String[] { "Gene", "Gene", "", "MA Score" }))
					.containsExactly("\"Gene\"", "\"Gene_2\"", "\"T\"", "\"MA_Score\"");
		}

		@Test
		void tableNamesAreMadeUnique() throws SQLException {
			Table first = db.createTable("SHOE.csv", new String[] { "a" });
			Table second = db.createTable("SHOE.csv", new String[] { "a" });
			Table third = db.createTable("shoe csv", new String[] { "a" });
			assertThat(first.getName()).isEqualTo("SHOE_csv");
			assertThat(second.getName()).isEqualTo("SHOE_csv_0");
			assertThat(third.getName()).isEqualTo("shoe_csv_1");
		}

		@Test
		void removedTableNameIsFreedForReuse() throws SQLException {
			// Regression: removeTable(String) compared the iterator with the name, so names were never freed.
			Table first = db.createTable("t", new String[] { "a" });
			db.removeTable(first);
			assertThat(db.isUniqueTableName("t")).isTrue();
			assertThat(db.createTable("t", new String[] { "a" }).getName()).isEqualTo("t");
		}
	}

	@Nested
	class Sql {

		@Test
		void createTableSql() {
			assertThat(Database.generateCreateTableSQL("T", new String[] { "\"a\"", "b" }, null))
					.isEqualTo("CREATE TABLE \"T\" (\"a\" " + Database.COLUMN_TYPE + ", \"b\" " + Database.COLUMN_TYPE + ")");
		}

		@Test
		void createTableSqlWithPrimaryKey() {
			assertThat(Database.generateCreateTableSQL("T", new String[] { "\"a\"", "\"b\"" }, new int[] { 1 }))
					.endsWith(", PRIMARY KEY (\"b\"))");
		}

		@Test
		void createTableNeedsColumns() {
			assertThatThrownBy(() -> Database.generateCreateTableSQL("T", new String[0], null))
					.isInstanceOf(IllegalArgumentException.class);
		}

		@Test
		void insertSql() throws SQLException {
			Table t = db.createTable("T", new String[] { "a", "b" });
			assertThat(t.generateInsertRowQuery()).isEqualTo("INSERT INTO \"T\" (\"a\", \"b\") VALUES (?, ?)");
		}

		@Test
		void joinSqlSelectsTheRequestedLastColumn() throws SQLException {
			// Regression: the last selected column used the loop index instead of select[last].
			Table a = db.createTable("A", new String[] { "c0", "c1", "c2" });
			Table b = db.createTable("B", new String[] { "k" });
			Join join = db.createJoin(a, new int[] { 0, 2 }, new int[] { 0 }, b, new int[0], new int[] { 0 }, Join.Type.INNER);
			assertThat(Database.generateSelectSQL(join)).isEqualTo("SELECT A.\"c0\", A.\"c2\"");
		}

		@Test
		void joinSqlForEachType() throws SQLException {
			Table a = db.createTable("A", new String[] { "k", "v" });
			Table b = db.createTable("B", new String[] { "k", "w" });
			String base = "SELECT A.\"v\", B.\"w\" FROM \"A\" A %s JOIN \"B\" B ON A.\"k\" = B.\"k\"";
			assertThat(sql(a, b, Join.Type.INNER)).isEqualTo(String.format(base, "INNER"));
			assertThat(sql(a, b, Join.Type.LEFT_INCLUSIVE)).isEqualTo(String.format(base, "LEFT"));
			assertThat(sql(a, b, Join.Type.LEFT_EXCLUSIVE)).isEqualTo(String.format(base, "LEFT") + " WHERE (B.\"k\" IS NULL)");
			assertThat(sql(a, b, Join.Type.RIGHT_INCLUSIVE)).isEqualTo(String.format(base, "RIGHT"));
			assertThat(sql(a, b, Join.Type.RIGHT_EXCLUSIVE)).isEqualTo(String.format(base, "RIGHT") + " WHERE (A.\"k\" IS NULL)");
			assertThat(sql(a, b, Join.Type.FULL_OUTER_INCLUSIVE)).isEqualTo(String.format(base, "FULL"));
			assertThat(sql(a, b, Join.Type.FULL_OUTER_EXCLUSIVE))
					.isEqualTo(String.format(base, "FULL") + " WHERE (A.\"k\" IS NULL) OR (B.\"k\" IS NULL)");
		}

		private String sql(Table a, Table b, Join.Type type) {
			return Database.generateJoinQuery(db.createJoin(a, new int[] { 1 }, new int[] { 0 }, b, new int[] { 1 }, new int[] { 0 }, type));
		}

		@Test
		void multipleKeysAreAnded() throws SQLException {
			Table a = db.createTable("A", new String[] { "k1", "k2" });
			Table b = db.createTable("B", new String[] { "k1", "k2" });
			Join join = db.createJoin(a, new int[] { 0 }, new int[] { 0, 1 }, b, new int[0], new int[] { 0, 1 }, Join.Type.LEFT_EXCLUSIVE);
			assertThat(Database.generateOnSQL(join)).isEqualTo("ON A.\"k1\" = B.\"k1\" AND A.\"k2\" = B.\"k2\"");
			assertThat(Database.generateWhereSQL(join)).isEqualTo("WHERE (B.\"k1\" IS NULL AND B.\"k2\" IS NULL)");
		}

		@Test
		void selectFromOnlyOneSide() throws SQLException {
			Table a = db.createTable("A", new String[] { "k" });
			Table b = db.createTable("B", new String[] { "k", "w" });
			Join join = db.createJoin(a, new int[0], new int[] { 0 }, b, new int[] { 1 }, new int[] { 0 }, Join.Type.INNER);
			assertThat(Database.generateSelectSQL(join)).isEqualTo("SELECT B.\"w\"");
		}

		@Test
		void joinTypeFlags() throws SQLException {
			Table a = db.createTable("A", new String[] { "k" });
			for (Join.Type type : Join.Type.values()) {
				Join join = db.createJoin(a, new int[] { 0 }, new int[] { 0 }, a, new int[0], new int[] { 0 }, type);
				boolean exclusive = type.name().endsWith("EXCLUSIVE");
				assertThat(join.hasWhereStatement()).as(type.name()).isEqualTo(exclusive);
			}
		}
	}

	@Nested
	class JoinValidation {

		Table a;
		Table b;

		@BeforeEach
		void tables() throws SQLException {
			a = db.createTable("A", new String[] { "k", "v" });
			b = db.createTable("B", new String[] { "k" });
		}

		@Test
		void needsKeys() {
			assertThatThrownBy(() -> db.createJoin(a, new int[] { 0 }, new int[0], b, new int[0], new int[0], Join.Type.INNER))
					.isInstanceOf(IllegalArgumentException.class).hasMessageContaining("key");
		}

		@Test
		void needsSameNumberOfKeys() {
			assertThatThrownBy(() -> db.createJoin(a, new int[] { 0 }, new int[] { 0, 1 }, b, new int[0], new int[] { 0 }, Join.Type.INNER))
					.isInstanceOf(IllegalArgumentException.class);
		}

		@Test
		void needsASelectedColumn() {
			assertThatThrownBy(() -> db.createJoin(a, new int[0], new int[] { 0 }, b, new int[0], new int[] { 0 }, Join.Type.INNER))
					.isInstanceOf(IllegalArgumentException.class).hasMessageContaining("select");
		}

		@Test
		void rejectsColumnOutOfRange() {
			assertThatThrownBy(() -> db.createJoin(a, new int[] { 5 }, new int[] { 0 }, b, new int[0], new int[] { 0 }, Join.Type.INNER))
					.isInstanceOf(IllegalArgumentException.class).hasMessageContaining("selectA");
			assertThatThrownBy(() -> db.createJoin(a, new int[] { 0 }, new int[] { 0 }, b, new int[0], new int[] { -1 }, Join.Type.INNER))
					.isInstanceOf(IllegalArgumentException.class).hasMessageContaining("keyB");
		}

		@Test
		void accessorsReturnCopies() {
			Join join = db.createJoin(a, new int[] { 1 }, new int[] { 0 }, b, new int[] { 0 }, new int[] { 0 }, Join.Type.INNER);
			join.getSelectA()[0] = 99;
			assertThat(join.getSelectA()).containsExactly(1);
			assertThat(join.getTableA()).isSameAs(a);
			assertThat(join.getTableB()).isSameAs(b);
			assertThat(join.getJoinType()).isEqualTo(Join.Type.INNER);
			assertThat(join.getSqlJoinKeyword()).isEqualTo("INNER");
		}
	}

	@Nested
	class Data {

		@Test
		void insertAndReadBack() throws SQLException {
			Table t = db.createTable("Genes", new String[] { "Gene", "Score" });
			t.insertRows(rows(new Object[] { "TP53", 1 }, new Object[] { "EGFR", 2.5 }));
			assertThat(asLists(t.getTable())).containsExactly(row("TP53", "1"), row("EGFR", "2.5"));
			assertThat(t.getRowCount()).isEqualTo(2);
			assertThat(t.getColumnCount()).isEqualTo(2);
		}

		@Test
		void nullsStayNull() throws SQLException {
			// Regression: nulls used to be stored as the text "null".
			Table t = db.createTable("T", new String[] { "a", "b" });
			t.insertRows(rows(new Object[] { null, "x" }));
			assertThat(asLists(t.getTable())).containsExactly(row(null, "x"));
		}

		@Test
		void shortRowsArePadded() throws SQLException {
			Table t = db.createTable("T", new String[] { "a", "b", "c" });
			t.insertRows(rows(new Object[] { "1" }));
			assertThat(asLists(t.getTable())).containsExactly(row("1", null, null));
		}

		@Test
		void longRowsAreRejectedAndNothingIsInserted() throws SQLException {
			Table t = db.createTable("T", new String[] { "a" });
			assertThatThrownBy(() -> t.insertRows(rows(new Object[] { "ok" }, new Object[] { "1", "2" })))
					.isInstanceOf(IllegalArgumentException.class);
			assertThat(t.getTable()).isEmpty();
		}

		@Test
		void emptyInsert() throws SQLException {
			Table t = db.createTable("T", new String[] { "a" });
			assertThat(t.insertRows(rows())).isEmpty();
			assertThat(t.getTable()).isEmpty();
		}

		@Test
		void oddNamesWork() throws SQLException {
			Table t = db.createTable("SELECT", new String[] { "FROM", "where", "a\"b", "1st", "", "Gene", "gene" });
			t.insertRows(rows(new Object[] { "1", "2", "3", "4", "5", "6", "7" }));
			assertThat(asLists(t.getTable())).containsExactly(row("1", "2", "3", "4", "5", "6", "7"));
			assertThat(Database.unquote(t.getIdentifiers()))
					.containsExactly("FROM", "where", "a_b", "T_1st", "T", "Gene", "gene_2");
		}

		@Test
		void longValues() throws SQLException {
			String big = "x".repeat(100_000);
			Table t = db.createTable("T", new String[] { "a" });
			t.insertRows(rows(new Object[] { big }));
			assertThat(t.getTable().get(0)[0]).isEqualTo(big);
		}

		@Test
		void specialCharactersInValues() throws SQLException {
			Table t = db.createTable("T", new String[] { "a" });
			String nasty = "'; DROP TABLE \"T\"; --";
			t.insertRows(rows(new Object[] { nasty }, new Object[] { "日本" }));
			assertThat(asLists(t.getTable())).containsExactly(row(nasty), row("日本"));
		}

		@Test
		void manyRows() throws SQLException {
			Table t = db.createTable("T", new String[] { "a", "b" });
			List<Object[]> rows = new ArrayList<>();
			for (int i = 0; i < 20_000; i++) {
				rows.add(new Object[] { "g" + i, i });
			}
			t.insertRows(rows);
			assertThat(t.getTable()).hasSize(20_000);
		}

		@Test
		void removeTable() throws SQLException {
			Table t = db.createTable("T", new String[] { "a" });
			assertThat(db.getTableCount()).isEqualTo(1);
			db.removeTable(t);
			assertThat(t.existsInDatabase()).isFalse();
			assertThat(db.getTableCount()).isZero();
			assertThatThrownBy(t::getTable).isInstanceOf(SQLException.class);
			assertThatThrownBy(() -> t.insertRows(rows(new Object[] { "x" }))).isInstanceOf(SQLException.class);
			db.removeTable(t); // second remove is harmless
			db.removeTable(null);
		}

		@Test
		void tablesFromAnotherDatabaseAreIgnoredByRemove() throws SQLException {
			try (Database other = Database.createInMemory()) {
				Table foreign = other.createTable("T", new String[] { "a" });
				db.removeTable(foreign);
				assertThat(foreign.existsInDatabase()).isTrue();
			}
		}

		@Test
		void tableEquality() throws SQLException {
			Table t = db.createTable("T", new String[] { "a" });
			Table u = db.createTable("U", new String[] { "a" });
			assertThat(t).isEqualTo(t).isNotEqualTo(u).isNotEqualTo("T");
			assertThat(t.hashCode()).isEqualTo(t.hashCode());
			assertThat(t.toString()).contains("T");
			assertThat(t.getDatabase()).isSameAs(db);
			assertThat(t.getColumnIdentifier(0)).isEqualTo("\"a\"");
		}

		@Test
		void closedDatabaseRejectsWork() throws SQLException {
			Table t = db.createTable("T", new String[] { "a" });
			db.close();
			assertThat(db.isClosed()).isTrue();
			assertThatThrownBy(() -> db.createTable("U", new String[] { "a" })).isInstanceOf(SQLException.class);
			assertThatThrownBy(t::getTable).isInstanceOf(SQLException.class);
			db.close(); // idempotent
		}

		@Test
		void databasesAreIndependent() throws SQLException {
			try (Database other = Database.createInMemory()) {
				db.createTable("T", new String[] { "a" }).insertRows(rows(new Object[] { "mine" }));
				Table theirs = other.createTable("T", new String[] { "a" });
				assertThat(theirs.getTable()).isEmpty();
				assertThat(other.getDatabaseName()).isNotEqualTo(db.getDatabaseName());
			}
		}

		@Test
		void sharedInstanceIsReused() {
			assertThat(Database.getInstance()).isSameAs(Database.getInstance());
		}
	}

	/**
	 * Every join type against a small, hand-checked example.
	 *
	 * <pre>
	 * Expression (A)       Pathways (B)
	 * Gene   Score         Gene   Pathway
	 * TP53   1             EGFR   ErbB
	 * EGFR   2             BRCA1  DNA repair
	 * BRCA1  3             MYC    Cell cycle
	 *                      EGFR   MAPK
	 * </pre>
	 */
	@Nested
	class Joins {

		Table expression;
		Table pathways;

		@BeforeEach
		void tables() throws SQLException {
			expression = db.createTable("Expression", new String[] { "Gene", "Score" });
			expression.insertRows(rows(new Object[] { "TP53", "1" }, new Object[] { "EGFR", "2" }, new Object[] { "BRCA1", "3" }));
			pathways = db.createTable("Pathways", new String[] { "Gene", "Pathway" });
			pathways.insertRows(rows(new Object[] { "EGFR", "ErbB" }, new Object[] { "BRCA1", "DNA repair" },
					new Object[] { "MYC", "Cell cycle" }, new Object[] { "EGFR", "MAPK" }));
		}

		static Stream<Arguments> expected() {
			List<Object> egfrErbB = row("EGFR", "2", "EGFR", "ErbB");
			List<Object> egfrMapk = row("EGFR", "2", "EGFR", "MAPK");
			List<Object> brca1 = row("BRCA1", "3", "BRCA1", "DNA repair");
			List<Object> tp53Only = row("TP53", "1", null, null);
			List<Object> mycOnly = row(null, null, "MYC", "Cell cycle");
			return Stream.of(
					Arguments.of(Join.Type.INNER, List.of(egfrErbB, egfrMapk, brca1)),
					Arguments.of(Join.Type.LEFT_INCLUSIVE, List.of(egfrErbB, egfrMapk, brca1, tp53Only)),
					Arguments.of(Join.Type.LEFT_EXCLUSIVE, List.of(tp53Only)),
					Arguments.of(Join.Type.RIGHT_INCLUSIVE, List.of(egfrErbB, egfrMapk, brca1, mycOnly)),
					Arguments.of(Join.Type.RIGHT_EXCLUSIVE, List.of(mycOnly)),
					Arguments.of(Join.Type.FULL_OUTER_INCLUSIVE, List.of(egfrErbB, egfrMapk, brca1, tp53Only, mycOnly)),
					Arguments.of(Join.Type.FULL_OUTER_EXCLUSIVE, List.of(tp53Only, mycOnly)));
		}

		@ParameterizedTest(name = "{0}")
		@MethodSource("expected")
		void joinGivesTheExpectedRows(Join.Type type, List<List<Object>> expectedRows) throws SQLException {
			Join join = db.createJoin(expression, new int[] { 0, 1 }, new int[] { 0 }, pathways, new int[] { 0, 1 }, new int[] { 0 }, type);
			assertThat(asLists(db.join(join))).containsExactlyInAnyOrderElementsOf(expectedRows);
		}

		@ParameterizedTest(name = "{0}")
		@EnumSource(Join.Type.class)
		void joinAndCreateStoresTheSameRows(Join.Type type) throws SQLException {
			Join join = db.createJoin(expression, new int[] { 0, 1 }, new int[] { 0 }, pathways, new int[] { 0, 1 }, new int[] { 0 }, type);
			List<Object[]> direct = db.join(join);
			Table created = db.joinAndCreate("Result " + type, join);
			assertThat(created.getColumnCount()).isEqualTo(4);
			assertThat(Database.unquote(created.getIdentifiers())).containsExactly("Gene", "Score", "Gene_2", "Pathway");
			assertThat(asLists(created.getTable())).containsExactlyInAnyOrderElementsOf(asLists(direct));
		}

		@Test
		void selectSubsetOfColumns() throws SQLException {
			Join join = db.createJoin(expression, new int[] { 1 }, new int[] { 0 }, pathways, new int[] { 1 }, new int[] { 0 }, Join.Type.INNER);
			assertThat(asLists(db.join(join))).containsExactlyInAnyOrder(row("2", "ErbB"), row("2", "MAPK"), row("3", "DNA repair"));
		}

		@Test
		void selectOnlyFromB() throws SQLException {
			Join join = db.createJoin(expression, new int[0], new int[] { 0 }, pathways, new int[] { 1 }, new int[] { 0 }, Join.Type.RIGHT_EXCLUSIVE);
			assertThat(asLists(db.join(join))).containsExactly(row("Cell cycle"));
		}

		@Test
		void selfJoin() throws SQLException {
			Join join = db.createJoin(pathways, new int[] { 1 }, new int[] { 0 }, pathways, new int[] { 1 }, new int[] { 0 }, Join.Type.INNER);
			// EGFR appears twice so it pairs 2x2; BRCA1 and MYC pair with themselves.
			assertThat(db.join(join)).hasSize(6);
		}

		@Test
		void twoKeys() throws SQLException {
			Table left = db.createTable("L", new String[] { "Gene", "Species", "Score" });
			left.insertRows(rows(new Object[] { "Tp53", "mouse", "1" }, new Object[] { "Tp53", "rat", "2" }));
			Table right = db.createTable("R", new String[] { "Gene", "Species", "Probe" });
			right.insertRows(rows(new Object[] { "Tp53", "mouse", "1426538_a_at" }, new Object[] { "Tp53", "human", "x" }));
			Join join = db.createJoin(left, new int[] { 0, 1, 2 }, new int[] { 0, 1 }, right, new int[] { 2 }, new int[] { 0, 1 }, Join.Type.LEFT_INCLUSIVE);
			assertThat(asLists(db.join(join))).containsExactlyInAnyOrder(
					row("Tp53", "mouse", "1", "1426538_a_at"),
					row("Tp53", "rat", "2", null));
		}

		@Test
		void keysAreCaseSensitive() throws SQLException {
			Table upper = db.createTable("U", new String[] { "Gene" });
			upper.insertRows(rows(new Object[] { "TP53" }));
			Table lower = db.createTable("Lo", new String[] { "Gene" });
			lower.insertRows(rows(new Object[] { "Tp53" }));
			Join join = db.createJoin(upper, new int[] { 0 }, new int[] { 0 }, lower, new int[] { 0 }, new int[] { 0 }, Join.Type.INNER);
			assertThat(db.join(join)).isEmpty();
		}

		@Test
		void joinOnRemovedTableFails() throws SQLException {
			Join join = db.createJoin(expression, new int[] { 0 }, new int[] { 0 }, pathways, new int[] { 0 }, new int[] { 0 }, Join.Type.INNER);
			db.removeTable(pathways);
			assertThatThrownBy(() -> db.join(join)).isInstanceOf(SQLException.class);
		}

		@Test
		void joinWithEmptyTable() throws SQLException {
			Table empty = db.createTable("Empty", new String[] { "Gene" });
			Join inner = db.createJoin(expression, new int[] { 0 }, new int[] { 0 }, empty, new int[] { 0 }, new int[] { 0 }, Join.Type.INNER);
			Join left = db.createJoin(expression, new int[] { 0 }, new int[] { 0 }, empty, new int[] { 0 }, new int[] { 0 }, Join.Type.LEFT_EXCLUSIVE);
			assertThat(db.join(inner)).isEmpty();
			assertThat(db.join(left)).hasSize(3);
		}
	}
}
