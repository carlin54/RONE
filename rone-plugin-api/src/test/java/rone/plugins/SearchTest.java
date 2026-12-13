package rone.plugins;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SearchTest {

	static class EchoSearch extends Search {
		EchoSearch() {
			super("Echo", new String[] { "In", "Out" });
		}

		@Override
		public ArrayList<Object[]> getSearchResults(Object[] selection) {
			ArrayList<Object[]> rows = new ArrayList<>();
			for (Object o : selection) {
				rows.add(new Object[] { o, o + "!" });
			}
			return rows;
		}
	}

	@Test
	void defaults() {
		Search search = new EchoSearch();
		assertThat(search.getTitle()).isEqualTo("Echo");
		assertThat(search.getColumnIdentifers()).containsExactly("In", "Out");
		assertThat(search.getMaximumSearchSize()).isEqualTo(1);
		assertThat(search.getThreadPoolSize()).isEqualTo(1);
		assertThat(search.getSelectionRequests()).isNull();
	}

	@ParameterizedTest
	@CsvSource({ "5,5", "1,1", "0,1", "-3,1" })
	void searchSizeIsAtLeastOne(int given, int expected) {
		Search search = new EchoSearch();
		search.setSearchSize(given);
		assertThat(search.getMaximumSearchSize()).isEqualTo(expected);
	}

	@ParameterizedTest
	@CsvSource({ "8,8", "1,1", "0,1", "-1,1" })
	void threadPoolSizeIsAtLeastOne(int given, int expected) {
		Search search = new EchoSearch();
		search.setThreadPoolSize(given);
		assertThat(search.getThreadPoolSize()).isEqualTo(expected);
	}

	@Test
	void uniqueRequestsDropDuplicatesNullsAndBlanksKeepingOrder() {
		Search search = new EchoSearch();
		search.setUniqueSearchRequests(new Object[] { "TP53", "EGFR", "TP53", null, " ", "", "BRCA1", "EGFR" });
		assertThat(search.getSelectionRequests()).containsExactly("TP53", "EGFR", "BRCA1");
	}

	@Test
	void plainRequestsAreKeptAsGiven() {
		Search search = new EchoSearch();
		Object[] requests = { "A", "A" };
		search.setSearchRequests(requests);
		assertThat(search.getSelectionRequests()).containsExactly("A", "A");
	}

	@Test
	void columnsAreCopied() {
		Search search = new EchoSearch();
		search.getColumnIdentifers()[0] = "changed";
		assertThat(search.getColumnIdentifers()).containsExactly("In", "Out");
	}

	@Test
	void rejectsNoColumns() {
		assertThatThrownBy(() -> new Search("x", new String[0]) {
			@Override
			public ArrayList<Object[]> getSearchResults(Object[] selection) {
				return null;
			}
		}).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void rejectsNullTitle() {
		assertThatThrownBy(() -> new Search(null, new String[] { "a" }) {
			@Override
			public ArrayList<Object[]> getSearchResults(Object[] selection) {
				return null;
			}
		}).isInstanceOf(NullPointerException.class);
	}

	@Test
	void extensionHoldsItsCallback() {
		SearchExtension extension = new SearchExtension() {
			@Override
			public javax.swing.JMenu getMenu() {
				return null;
			}
		};
		assertThat(extension.getCallback()).isNull();
		SearchCallback callback = new SearchCallback() {
			@Override
			public void startSearch(Search search) {
			}

			@Override
			public Selection getSelection() {
				return new Selection(null, null);
			}
		};
		extension.setSearchCallback(callback);
		assertThat(extension.getCallback()).isSameAs(callback);
	}
}
