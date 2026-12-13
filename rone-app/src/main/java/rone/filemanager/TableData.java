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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * A parsed table: column headers plus rows of cells. Every row has exactly
 * {@code headers.length} cells; missing cells are {@code null}.
 */
public final class TableData {

	private final String[] mHeaders;
	private final ArrayList<Object[]> mRows;

	public TableData(String[] headers, List<Object[]> rows) {
		this.mHeaders = Objects.requireNonNull(headers, "headers").clone();
		this.mRows = new ArrayList<>(Objects.requireNonNull(rows, "rows"));
	}

	public String[] getHeaders() {
		return mHeaders.clone();
	}

	/** The rows. The returned list is a copy; the cell arrays are shared. */
	public ArrayList<Object[]> getRows() {
		return new ArrayList<>(mRows);
	}

	public int getRowCount() {
		return mRows.size();
	}

	public int getColumnCount() {
		return mHeaders.length;
	}

	public Object getCell(int row, int column) {
		return mRows.get(row)[column];
	}

	/**
	 * Makes a rectangular table from ragged input. The width is the widest of the header
	 * and every row. Short rows are padded with {@code null}; missing or blank headers
	 * become {@code "Column N"} (1-based).
	 */
	public static TableData rectangular(String[] headers, List<? extends Object[]> rows) {
		int width = headers == null ? 0 : headers.length;
		for (Object[] row : rows) {
			width = Math.max(width, row.length);
		}
		String[] fixedHeaders = new String[width];
		for (int i = 0; i < width; i++) {
			String header = headers != null && i < headers.length ? headers[i] : null;
			fixedHeaders[i] = header == null || header.trim().isEmpty() ? "Column " + (i + 1) : header.trim();
		}
		List<Object[]> fixedRows = new ArrayList<>(rows.size());
		for (Object[] row : rows) {
			fixedRows.add(row.length == width ? row : Arrays.copyOf(row, width));
		}
		return new TableData(fixedHeaders, fixedRows);
	}

	@Override
	public String toString() {
		return "TableData[headers=" + Arrays.toString(mHeaders) + ", rows=" + mRows.size() + "]";
	}
}
