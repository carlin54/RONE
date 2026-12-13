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
package rone.plugins;

import java.util.ArrayList;
import java.util.List;

/** The cells selected in RONE's active tab: column names plus rows. */
public class Selection {

	private final ArrayList<Object[]> mSelected;
	private final String[] mColumns;

	public Selection(String[] columns, List<Object[]> selection) {
		mColumns = columns == null ? new String[0] : columns.clone();
		mSelected = selection == null ? new ArrayList<>() : new ArrayList<>(selection);
	}

	public ArrayList<Object[]> getSelected() {
		return mSelected;
	}

	public String[] getColumns() {
		return mColumns.clone();
	}

	/** Every cell, row by row, as text. Empty cells become {@code ""}. */
	public String[] toStringArray() {
		List<String> cells = new ArrayList<>();
		for (Object[] row : mSelected) {
			for (Object cell : row) {
				cells.add(cell == null ? "" : cell.toString());
			}
		}
		return cells.toArray(new String[0]);
	}

	/** Every cell, row by row. */
	public Object[] toObjectArray() {
		List<Object> cells = new ArrayList<>();
		for (Object[] row : mSelected) {
			for (Object cell : row) {
				cells.add(cell);
			}
		}
		return cells.toArray();
	}

	/** Every cell of one column (by its position in the selection). */
	public Object[] getColumn(int colIndex) {
		Object[] column = new Object[mSelected.size()];
		for (int i = 0; i < column.length; i++) {
			column[i] = mSelected.get(i)[colIndex];
		}
		return column;
	}

	/** Rows {@code begin} (inclusive) to {@code end} (exclusive), clipped to the selection. */
	public ArrayList<Object[]> getRows(int begin, int end) {
		int from = Math.max(0, begin);
		int to = Math.min(mSelected.size(), end);
		return from >= to ? new ArrayList<>() : new ArrayList<>(mSelected.subList(from, to));
	}

	public Object getCell(int rowIndex, int colIndex) {
		return mSelected.get(rowIndex)[colIndex];
	}

	public int numRows() {
		return mSelected.size();
	}

	public int numCols() {
		return mColumns.length;
	}

	public boolean isEmpty() {
		return mSelected.isEmpty();
	}
}
