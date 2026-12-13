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
import java.util.Arrays;
import java.util.Objects;

/**
 * One search to run against an external data source.
 *
 * <p>RONE splits the {@linkplain #getSelectionRequests() requests} into batches of
 * {@link #getMaximumSearchSize()} and calls {@link #getSearchResults(Object[])} for each
 * batch, using up to {@link #getThreadPoolSize()} threads at once. Every returned row
 * should have one cell per {@linkplain #getColumnIdentifers() column}; shorter rows are
 * padded and longer rows are cut.
 */
public abstract class Search {

	private final String mTitle;
	private final String[] mColumnIdentifers;
	private int mMaximumSearchSize = 1;
	private int mThreadPoolSize = 1;
	private Object[] mSelectionRequests;

	/**
	 * @param title             the name of the results tab
	 * @param columnIdentifiers the column names of the results
	 */
	public Search(String title, String[] columnIdentifiers) {
		mTitle = Objects.requireNonNull(title, "title");
		mColumnIdentifers = Objects.requireNonNull(columnIdentifiers, "columnIdentifiers").clone();
		if (mColumnIdentifers.length == 0) {
			throw new IllegalArgumentException("A search needs at least one result column");
		}
	}

	public String getTitle() 							{ return mTitle; }
	public String[] getColumnIdentifers()				{ return mColumnIdentifers.clone(); }
	public int getMaximumSearchSize() 					{ return mMaximumSearchSize; }
	public int getThreadPoolSize() 						{ return mThreadPoolSize; }
	public Object[] getSelectionRequests()				{ return mSelectionRequests; }

	/** Requests per call to {@link #getSearchResults(Object[])}; values below 1 become 1. */
	public void setSearchSize(int searchSize) {
		mMaximumSearchSize = Math.max(1, searchSize);
	}

	/** Maximum calls running at the same time; values below 1 become 1. */
	public void setThreadPoolSize(int threadPoolSize) {
		mThreadPoolSize = Math.max(1, threadPoolSize);
	}

	public void setSearchRequests(Object[] selection) {
		mSelectionRequests = selection;
	}

	/** Sets the requests, dropping duplicates, {@code null}s and blank strings, keeping order. */
	public void setUniqueSearchRequests(Object[] selection) {
		mSelectionRequests = Arrays.stream(selection)
				.filter(Objects::nonNull)
				.filter(o -> !o.toString().trim().isEmpty())
				.distinct()
				.toArray(Object[]::new);
	}

	/**
	 * Looks up one batch of requests. Called on a background thread.
	 *
	 * @return result rows (may be empty or {@code null} for no results)
	 */
	public abstract ArrayList<Object[]> getSearchResults(Object[] selection);
}
