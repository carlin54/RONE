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
package rone.filemanager;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * An in-memory SQL database (HSQLDB) that backs every table shown in RONE.
 *
 * <p>Each tab in the UI owns one {@link Table}. Joins between tabs are run as SQL
 * {@code JOIN} queries and their results stored as a new {@link Table}.
 *
 * <p>All cell values are stored as text. Table and column names given by the user are
 * never placed in SQL directly: they are reduced to safe identifiers (see
 * {@link #makeNameSafe(String)}) and always double-quoted.
 *
 * <p>The application uses one shared instance ({@link #getInstance()}). Tests can create
 * isolated instances with {@link #createInMemory()}.
 */
public final class Database implements AutoCloseable {

	/** Column type used for every cell. HSQLDB stores in-memory strings without padding. */
	static final String COLUMN_TYPE = "VARCHAR(1048576)";

	private static Database sharedInstance;

	private final String mDatabaseName;
	private final Connection mConnection;
	/** Table names in use, upper-cased so that uniqueness is case-insensitive. */
	private final Set<String> mTableNames = new HashSet<>();
	private boolean mClosed;

	private Database(String databaseName) throws SQLException {
		this.mDatabaseName = databaseName;
		this.mConnection = DriverManager.getConnection("jdbc:hsqldb:mem:" + databaseName, "SA", "");
	}

	/**
	 * Returns the database shared by the whole application, creating it on first use.
	 *
	 * @throws IllegalStateException if the in-memory database cannot be created
	 */
	public static synchronized Database getInstance() {
		if (sharedInstance == null || sharedInstance.isClosed()) {
			try {
				sharedInstance = createInMemory();
			} catch (SQLException e) {
				throw new IllegalStateException("Could not create the in-memory database", e);
			}
		}
		return sharedInstance;
	}

	/** Creates a new, empty, independent in-memory database. */
	public static Database createInMemory() throws SQLException {
		return new Database("rone-" + UUID.randomUUID());
	}

	public String getDatabaseName() {
		return mDatabaseName;
	}

	public synchronized boolean isClosed() {
		return mClosed;
	}

	/** Shuts the in-memory database down and frees its memory. Safe to call twice. */
	@Override
	public synchronized void close() throws SQLException {
		if (mClosed) {
			return;
		}
		mClosed = true;
		try (Statement statement = mConnection.createStatement()) {
			statement.execute("SHUTDOWN");
		} finally {
			mConnection.close();
			mTableNames.clear();
		}
	}

	// ---------------------------------------------------------------------------------
	// Names
	// ---------------------------------------------------------------------------------

	/**
	 * Reduces any text to a safe SQL identifier: letters, digits and underscores only,
	 * never empty, never starting with a digit.
	 *
	 * <pre>
	 * "Gene Symbol"  -&gt; "Gene_Symbol"
	 * "MA Score (%)" -&gt; "MA_Score"
	 * "123.csv"      -&gt; "T_123_csv"
	 * ""             -&gt; "T"
	 * </pre>
	 */
	public static String makeNameSafe(String str) {
		String name = str == null ? "" : str;
		name = name.replaceAll("[^A-Za-z0-9]+", "_");
		name = name.replaceAll("^_+", "").replaceAll("_+$", "");
		if (name.isEmpty()) {
			return "T";
		}
		if (Character.isDigit(name.charAt(0))) {
			name = "T_" + name;
		}
		return name;
	}

	/** Wraps an identifier in double quotes, doubling any embedded quote. */
	public static String quote(String identifier) {
		return '"' + identifier.replace("\"", "\"\"") + '"';
	}

	private static boolean isQuoted(String identifier) {
		return identifier.length() >= 2 && identifier.charAt(0) == '"'
				&& identifier.charAt(identifier.length() - 1) == '"';
	}

	/** Returns a name, based on {@code tableName}, that no table in this database uses. */
	public synchronized String makeUniqueTableName(String tableName) {
		if (isUniqueTableName(tableName)) {
			return tableName;
		}
		int i = 0;
		while (!isUniqueTableName(tableName + "_" + i)) {
			i++;
		}
		return tableName + "_" + i;
	}

	public synchronized boolean isUniqueTableName(String tableName) {
		return !mTableNames.contains(tableName.toUpperCase(Locale.ROOT));
	}

	public String makeTableNameSafe(String str) {
		return makeUniqueTableName(makeNameSafe(str));
	}

	/**
	 * Makes column names unique, ignoring case. The first use of a name is kept; later
	 * duplicates get {@code _2}, {@code _3} and so on, skipping names already taken.
	 */
	public static String[] makeColumnIdentifiersUnique(String[] columnNames) {
		String[] unique = new String[columnNames.length];
		Set<String> used = new HashSet<>();
		for (int i = 0; i < columnNames.length; i++) {
			String name = columnNames[i];
			if (used.add(name.toUpperCase(Locale.ROOT))) {
				unique[i] = name;
				continue;
			}
			int suffix = 2;
			while (!used.add((name + "_" + suffix).toUpperCase(Locale.ROOT))) {
				suffix++;
			}
			unique[i] = name + "_" + suffix;
		}
		return unique;
	}

	/** Safe, unique, quoted SQL identifiers for the given column names. */
	public static String[] makeColumnIdentifiersSafe(String[] columnNames) {
		String[] safe = new String[columnNames.length];
		for (int i = 0; i < columnNames.length; i++) {
			safe[i] = makeNameSafe(columnNames[i]);
		}
		safe = makeColumnIdentifiersUnique(safe);
		for (int i = 0; i < safe.length; i++) {
			safe[i] = quote(safe[i]);
		}
		return safe;
	}

	// ---------------------------------------------------------------------------------
	// Tables
	// ---------------------------------------------------------------------------------

	/**
	 * Builds the {@code CREATE TABLE} statement. {@code tableName} and {@code columnNames}
	 * must already be safe; column names may already be quoted.
	 */
	public static String generateCreateTableSQL(String tableName, String[] columnNames, int[] primaryKeys) {
		if (columnNames.length == 0) {
			throw new IllegalArgumentException("A table needs at least one column");
		}
		StringBuilder sql = new StringBuilder("CREATE TABLE ").append(quote(tableName)).append(" (");
		for (int i = 0; i < columnNames.length; i++) {
			if (i > 0) {
				sql.append(", ");
			}
			sql.append(quoteIfNeeded(columnNames[i])).append(' ').append(COLUMN_TYPE);
		}
		if (primaryKeys != null && primaryKeys.length > 0) {
			sql.append(", PRIMARY KEY (");
			for (int i = 0; i < primaryKeys.length; i++) {
				if (i > 0) {
					sql.append(", ");
				}
				sql.append(quoteIfNeeded(columnNames[primaryKeys[i]]));
			}
			sql.append(')');
		}
		return sql.append(')').toString();
	}

	private static String quoteIfNeeded(String identifier) {
		return isQuoted(identifier) ? identifier : quote(identifier);
	}

	/** Creates an empty table. Same as {@link #createTable(String, String[], int[])} with no keys. */
	public Table createTable(String tableName, String[] columnNames) throws SQLException {
		return createTable(tableName, columnNames, null);
	}

	/**
	 * Creates an empty table. The table and column names are made safe and unique first,
	 * so any text may be passed in.
	 */
	public synchronized Table createTable(String tableName, String[] columnNames, int[] primaryKeys) throws SQLException {
		Objects.requireNonNull(columnNames, "columnNames");
		checkOpen();
		String safeTableName = makeTableNameSafe(tableName);
		String[] safeColumnIdentifiers = makeColumnIdentifiersSafe(columnNames);
		String sql = generateCreateTableSQL(safeTableName, safeColumnIdentifiers, primaryKeys);
		try (Statement statement = mConnection.createStatement()) {
			statement.execute(sql);
		}
		mTableNames.add(safeTableName.toUpperCase(Locale.ROOT));
		return new Table(this, safeTableName, safeColumnIdentifiers);
	}

	/** Drops a table. Does nothing if it was already removed. */
	public synchronized void removeTable(Table table) throws SQLException {
		if (table == null || !table.existsInDatabase() || table.mDatabase != this) {
			return;
		}
		if (!mClosed) {
			try (Statement statement = mConnection.createStatement()) {
				statement.executeUpdate("DROP TABLE " + quote(table.getName()));
			}
		}
		mTableNames.remove(table.getName().toUpperCase(Locale.ROOT));
		table.mExistsInDatabase = false;
	}

	/** Number of tables currently in the database. */
	public synchronized int getTableCount() {
		return mTableNames.size();
	}

	private void checkOpen() throws SQLException {
		if (mClosed) {
			throw new SQLException("The database has been closed");
		}
	}

	/** One table in the database. All values are strings; missing values are {@code null}. */
	public static final class Table {

		private final Database mDatabase;
		private final String mTableName;
		private final String[] mColumnIdentifiers;
		private int mRowCount;
		private boolean mExistsInDatabase = true;

		private Table(Database database, String tableName, String[] columnIdentifiers) {
			this.mDatabase = database;
			this.mTableName = tableName;
			this.mColumnIdentifiers = columnIdentifiers;
		}

		/** The safe SQL table name (without quotes). */
		public String getName() {
			return mTableName;
		}

		/** Quoted SQL column identifiers, in column order. */
		public String[] getIdentifiers() {
			return mColumnIdentifiers.clone();
		}

		public String getColumnIdentifier(int index) {
			return mColumnIdentifiers[index];
		}

		public int getColumnCount() {
			return mColumnIdentifiers.length;
		}

		public int getRowCount() {
			return mRowCount;
		}

		public boolean existsInDatabase() {
			return mExistsInDatabase;
		}

		public Database getDatabase() {
			return mDatabase;
		}

		/** Builds the parameterised {@code INSERT} statement for this table. */
		public String generateInsertRowQuery() {
			StringBuilder sql = new StringBuilder("INSERT INTO ").append(quote(mTableName)).append(" (");
			StringBuilder values = new StringBuilder(" VALUES (");
			for (int i = 0; i < mColumnIdentifiers.length; i++) {
				if (i > 0) {
					sql.append(", ");
					values.append(", ");
				}
				sql.append(mColumnIdentifiers[i]);
				values.append('?');
			}
			return sql.append(')').append(values).append(')').toString();
		}

		/**
		 * Inserts rows. A row shorter than the table is padded with {@code null}; a longer
		 * row is rejected. Each non-null cell is stored as {@code cell.toString()}.
		 *
		 * @return the update count per row
		 * @throws IllegalArgumentException if a row has more cells than the table has columns
		 */
		public int[] insertRows(List<Object[]> rows) throws SQLException {
			synchronized (mDatabase) {
				mDatabase.checkOpen();
				if (!mExistsInDatabase) {
					throw new SQLException("Table " + mTableName + " has been removed");
				}
				int columns = mColumnIdentifiers.length;
				for (Object[] row : rows) {
					if (row.length > columns) {
						throw new IllegalArgumentException("Row has " + row.length + " cells but table "
								+ mTableName + " has " + columns + " columns: " + Arrays.toString(row));
					}
				}
				if (rows.isEmpty()) {
					return new int[0];
				}
				try (PreparedStatement ps = mDatabase.mConnection.prepareStatement(generateInsertRowQuery())) {
					for (Object[] row : rows) {
						for (int i = 0; i < columns; i++) {
							Object cell = i < row.length ? row[i] : null;
							if (cell == null) {
								ps.setNull(i + 1, java.sql.Types.VARCHAR);
							} else {
								ps.setString(i + 1, cell.toString());
							}
						}
						ps.addBatch();
					}
					int[] result = ps.executeBatch();
					mRowCount += rows.size();
					return result;
				}
			}
		}

		/** Reads every row, in insertion order. */
		public ArrayList<Object[]> getTable() throws SQLException {
			synchronized (mDatabase) {
				mDatabase.checkOpen();
				try (Statement statement = mDatabase.mConnection.createStatement();
						ResultSet resultSet = statement.executeQuery("SELECT * FROM " + quote(mTableName))) {
					return getResults(resultSet);
				}
			}
		}

		@Override
		public boolean equals(Object o) {
			if (o == this) {
				return true;
			}
			if (!(o instanceof Table)) {
				return false;
			}
			Table t = (Table) o;
			return mDatabase == t.mDatabase && mTableName.equals(t.mTableName);
		}

		@Override
		public int hashCode() {
			return Objects.hash(System.identityHashCode(mDatabase), mTableName);
		}

		@Override
		public String toString() {
			return "Table[" + mTableName + ", columns=" + Arrays.toString(mColumnIdentifiers) + "]";
		}
	}

	// ---------------------------------------------------------------------------------
	// Joins
	// ---------------------------------------------------------------------------------

	public Join createJoin(Table tableA, int[] selectA, int[] keyA,
			Table tableB, int[] selectB, int[] keyB, Join.Type joinType) {
		return new Join(tableA, selectA, keyA, tableB, selectB, keyB, joinType);
	}

	/**
	 * A join between two tables: the columns to keep from each, the key columns that
	 * must be equal, and the kind of join.
	 */
	public static final class Join {

		/** The seven joins RONE offers. "Exclusive" joins keep only rows without a match. */
		public enum Type {
			LEFT_INCLUSIVE,
			LEFT_EXCLUSIVE,
			RIGHT_INCLUSIVE,
			RIGHT_EXCLUSIVE,
			FULL_OUTER_INCLUSIVE,
			FULL_OUTER_EXCLUSIVE,
			INNER
		}

		private static final Map<Type, String> TYPE_TO_SQL = new EnumMap<>(Type.class);
		static {
			TYPE_TO_SQL.put(Type.LEFT_INCLUSIVE, "LEFT");
			TYPE_TO_SQL.put(Type.LEFT_EXCLUSIVE, "LEFT");
			TYPE_TO_SQL.put(Type.RIGHT_INCLUSIVE, "RIGHT");
			TYPE_TO_SQL.put(Type.RIGHT_EXCLUSIVE, "RIGHT");
			TYPE_TO_SQL.put(Type.FULL_OUTER_INCLUSIVE, "FULL");
			TYPE_TO_SQL.put(Type.FULL_OUTER_EXCLUSIVE, "FULL");
			TYPE_TO_SQL.put(Type.INNER, "INNER");
		}

		private final Table mTableA;
		private final int[] mSelectA;
		private final int[] mKeyA;
		private final Table mTableB;
		private final int[] mSelectB;
		private final int[] mKeyB;
		private final Type mJoinType;

		private Join(Table tableA, int[] selectA, int[] keyA,
				Table tableB, int[] selectB, int[] keyB, Type joinType) {
			mTableA = Objects.requireNonNull(tableA, "tableA");
			mTableB = Objects.requireNonNull(tableB, "tableB");
			mSelectA = selectA == null ? new int[0] : selectA.clone();
			mSelectB = selectB == null ? new int[0] : selectB.clone();
			mKeyA = Objects.requireNonNull(keyA, "keyA").clone();
			mKeyB = Objects.requireNonNull(keyB, "keyB").clone();
			mJoinType = Objects.requireNonNull(joinType, "joinType");
			if (mKeyA.length == 0 || mKeyA.length != mKeyB.length) {
				throw new IllegalArgumentException("A join needs one or more key pairs; got "
						+ mKeyA.length + " key(s) for A and " + mKeyB.length + " for B");
			}
			if (mSelectA.length + mSelectB.length == 0) {
				throw new IllegalArgumentException("A join must select at least one column");
			}
			checkIndexes(mTableA, mSelectA, "selectA");
			checkIndexes(mTableA, mKeyA, "keyA");
			checkIndexes(mTableB, mSelectB, "selectB");
			checkIndexes(mTableB, mKeyB, "keyB");
		}

		private static void checkIndexes(Table table, int[] indexes, String what) {
			for (int index : indexes) {
				if (index < 0 || index >= table.getColumnCount()) {
					throw new IllegalArgumentException(what + " column index " + index
							+ " is outside table " + table.getName() + " (" + table.getColumnCount() + " columns)");
				}
			}
		}

		public Table getTableA()		{ return mTableA; }
		public int[] getSelectA()		{ return mSelectA.clone(); }
		public int[] getKeyA()			{ return mKeyA.clone(); }
		public Table getTableB()		{ return mTableB; }
		public int[] getSelectB()		{ return mSelectB.clone(); }
		public int[] getKeyB()			{ return mKeyB.clone(); }
		public Type getJoinType()		{ return mJoinType; }

		public String getSqlJoinKeyword() {
			return TYPE_TO_SQL.get(mJoinType);
		}

		public boolean hasWhereStatement() {
			return hasWhereStatementANull() || hasWhereStatementBNull();
		}

		/** True if rows whose A side is missing are wanted (right and full exclusive). */
		public boolean hasWhereStatementANull() {
			return mJoinType == Type.RIGHT_EXCLUSIVE || mJoinType == Type.FULL_OUTER_EXCLUSIVE;
		}

		/** True if rows whose B side is missing are wanted (left and full exclusive). */
		public boolean hasWhereStatementBNull() {
			return mJoinType == Type.LEFT_EXCLUSIVE || mJoinType == Type.FULL_OUTER_EXCLUSIVE;
		}
	}

	static final String ALIAS_A = "A";
	static final String ALIAS_B = "B";

	private static String column(String alias, Table table, int index) {
		return alias + "." + table.getColumnIdentifier(index);
	}

	/** The comma-separated select list for one side of a join. */
	public static String generateSelectForTableSQL(String alias, Table table, int[] select) {
		StringBuilder sql = new StringBuilder();
		for (int i = 0; i < select.length; i++) {
			if (i > 0) {
				sql.append(", ");
			}
			sql.append(column(alias, table, select[i]));
		}
		return sql.toString();
	}

	public static String generateSelectSQL(Join join) {
		String a = generateSelectForTableSQL(ALIAS_A, join.getTableA(), join.getSelectA());
		String b = generateSelectForTableSQL(ALIAS_B, join.getTableB(), join.getSelectB());
		if (a.isEmpty()) {
			return "SELECT " + b;
		}
		if (b.isEmpty()) {
			return "SELECT " + a;
		}
		return "SELECT " + a + ", " + b;
	}

	public static String generateOnSQL(Join join) {
		int[] keyA = join.getKeyA();
		int[] keyB = join.getKeyB();
		StringBuilder sql = new StringBuilder("ON ");
		for (int i = 0; i < keyA.length; i++) {
			if (i > 0) {
				sql.append(" AND ");
			}
			sql.append(column(ALIAS_A, join.getTableA(), keyA[i]))
				.append(" = ")
				.append(column(ALIAS_B, join.getTableB(), keyB[i]));
		}
		return sql.toString();
	}

	/**
	 * Builds the {@code IS NULL} test for one side of an exclusive join. After an outer
	 * join every key column of the missing side is null, so testing the keys is enough.
	 */
	public static String generateKeyIsNull(String alias, Table table, int[] keys) {
		StringBuilder sql = new StringBuilder();
		for (int i = 0; i < keys.length; i++) {
			if (i > 0) {
				sql.append(" AND ");
			}
			sql.append(column(alias, table, keys[i])).append(" IS NULL");
		}
		return sql.toString();
	}

	public static String generateWhereSQL(Join join) {
		boolean aIsNull = join.hasWhereStatementANull();
		boolean bIsNull = join.hasWhereStatementBNull();
		String aNull = "(" + generateKeyIsNull(ALIAS_A, join.getTableA(), join.getKeyA()) + ")";
		String bNull = "(" + generateKeyIsNull(ALIAS_B, join.getTableB(), join.getKeyB()) + ")";
		if (aIsNull && bIsNull) {
			return "WHERE " + aNull + " OR " + bNull;
		}
		if (aIsNull) {
			return "WHERE " + aNull;
		}
		if (bIsNull) {
			return "WHERE " + bNull;
		}
		return "";
	}

	/** The full SQL query for a join. */
	public static String generateJoinQuery(Join join) {
		String sql = generateSelectSQL(join)
				+ " FROM " + quote(join.getTableA().getName()) + " " + ALIAS_A
				+ " " + join.getSqlJoinKeyword() + " JOIN " + quote(join.getTableB().getName()) + " " + ALIAS_B
				+ " " + generateOnSQL(join);
		String where = generateWhereSQL(join);
		return where.isEmpty() ? sql : sql + " " + where;
	}

	/** Runs a join and returns its rows without storing them. */
	public synchronized ArrayList<Object[]> join(Join join) throws SQLException {
		checkOpen();
		try (Statement statement = mConnection.createStatement();
				ResultSet resultSet = statement.executeQuery(generateJoinQuery(join))) {
			return getResults(resultSet);
		}
	}

	/** Runs a join and stores the result as a new table named after {@code tableName}. */
	public synchronized Table joinAndCreate(String tableName, Join join) throws SQLException {
		checkOpen();
		try (Statement statement = mConnection.createStatement();
				ResultSet resultSet = statement.executeQuery(generateJoinQuery(join))) {
			String[] columnNames = getColumnNames(resultSet);
			ArrayList<Object[]> rows = getResults(resultSet);
			Table created = createTable(tableName, columnNames, null);
			created.insertRows(rows);
			return created;
		}
	}

	static String[] getColumnNames(ResultSet resultSet) throws SQLException {
		ResultSetMetaData metaData = resultSet.getMetaData();
		String[] names = new String[metaData.getColumnCount()];
		for (int i = 0; i < names.length; i++) {
			names[i] = metaData.getColumnLabel(i + 1);
		}
		return names;
	}

	static ArrayList<Object[]> getResults(ResultSet resultSet) throws SQLException {
		int columnCount = resultSet.getMetaData().getColumnCount();
		ArrayList<Object[]> rows = new ArrayList<>();
		while (resultSet.next()) {
			Object[] row = new Object[columnCount];
			for (int i = 0; i < columnCount; i++) {
				row[i] = resultSet.getString(i + 1);
			}
			rows.add(row);
		}
		return rows;
	}

	/** Convenience for tests and callers that only need the names. */
	public static List<String> unquote(String[] identifiers) {
		List<String> names = new ArrayList<>(identifiers.length);
		for (String identifier : identifiers) {
			names.add(isQuoted(identifier)
					? identifier.substring(1, identifier.length() - 1).replace("\"\"", "\"")
					: identifier);
		}
		return names;
	}
}
