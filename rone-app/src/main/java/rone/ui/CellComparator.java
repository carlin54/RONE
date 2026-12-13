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

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Comparator;

/**
 * Orders table cells the way a biologist expects: numbers by value ({@code 2 < 10},
 * {@code 1e-5 < 0.01}), text alphabetically ignoring case, numbers before text, and empty
 * cells last.
 */
public final class CellComparator implements Comparator<Object>, Serializable {

	private static final long serialVersionUID = 1L;

	public static final CellComparator INSTANCE = new CellComparator();

	private CellComparator() {
	}

	@Override
	public int compare(Object a, Object b) {
		String sa = a == null ? "" : a.toString().trim();
		String sb = b == null ? "" : b.toString().trim();
		boolean emptyA = sa.isEmpty();
		boolean emptyB = sb.isEmpty();
		if (emptyA || emptyB) {
			return Boolean.compare(emptyA, emptyB);
		}
		BigDecimal na = parseNumber(sa);
		BigDecimal nb = parseNumber(sb);
		if (na != null && nb != null) {
			int byValue = na.compareTo(nb);
			return byValue != 0 ? byValue : sa.compareTo(sb);
		}
		if (na != null) {
			return -1;
		}
		if (nb != null) {
			return 1;
		}
		int ignoringCase = String.CASE_INSENSITIVE_ORDER.compare(sa, sb);
		return ignoringCase != 0 ? ignoringCase : sa.compareTo(sb);
	}

	/** The number written in {@code text}, or {@code null} if it is not a plain number. */
	static BigDecimal parseNumber(String text) {
		char first = text.charAt(0);
		if (!(Character.isDigit(first) || first == '-' || first == '+' || first == '.')) {
			return null;
		}
		try {
			return new BigDecimal(text);
		} catch (NumberFormatException e) {
			return null;
		}
	}
}
