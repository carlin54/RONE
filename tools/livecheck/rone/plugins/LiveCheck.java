package rone.plugins;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import rone.plugins.EnsemblSearchPlugin.EnsemblSearch;
import rone.plugins.GProfilerSearchPlugin.ConvertSearch;
import rone.plugins.GProfilerSearchPlugin.GostSearch;
import rone.plugins.InterMineSearchPlugin.InterMineSearch;
import rone.plugins.InterMineSearchPlugin.Mine;
import rone.plugins.InterMineSearchPlugin.Query;
import rone.plugins.NcbiSearchPlugin.GeneSearch;
import rone.plugins.NcbiSearchPlugin.GeoSearch;
import rone.plugins.ReactomeSearchPlugin.ReactomeSearch;
import rone.plugins.StringSearchPlugin.StringEnrichmentSearch;
import rone.plugins.StringSearchPlugin.StringPartnersSearch;
import rone.plugins.TargetMineSearchPlugin.TargetMineSearch;
import rone.plugins.UniProtSearchPlugin.UniProtSearch;

/**
 * Runs every plugin search against the live services, the same code RONE runs when a menu
 * item is clicked, and prints one line per check. Not part of the gadget; built by
 * {@code ./build.sh livecheck}, run with the gadget's RONE jar and plugin jars on the class path:
 * <pre>java -cp "RONE-2.0.0.jar;plugins/*;livecheck.jar" rone.plugins.LiveCheck</pre>
 * Exit status is the number of failed checks.
 */
public final class LiveCheck {

	private static int failed;
	private static final List<String> FAILURES = new ArrayList<>();

	private LiveCheck() {
	}

	private static final String[] HUMAN = { "TP53", "EGFR", "NOTAGENE123" };
	private static final String[] MOUSE = { "Trp53", "Egfr" };
	private static final String[] RAT = { "Tp53", "Egfr" };

	static String[] genes(Species s) {
		return s == Species.HUMAN ? HUMAN : s == Species.MOUSE ? MOUSE : RAT;
	}

	static void check(String name, Supplier<Search> factory, String[] genes, int atLeast) {
		long start = System.currentTimeMillis();
		try {
			Search search = factory.get();
			search.setUniqueSearchRequests(genes);
			Object[] asked = search.getSelectionRequests();
			int size = search.getMaximumSearchSize();
			List<Object[]> rows = new ArrayList<>();
			for (int i = 0; i < asked.length; i += size) {
				Object[] batch = java.util.Arrays.copyOfRange(asked, i, Math.min(asked.length, i + size));
				rows.addAll(search.getSearchResults(batch));
			}
			long ms = System.currentTimeMillis() - start;
			int width = search.getColumnIdentifers().length;
			for (Object[] r : rows) {
				if (r.length != width) {
					throw new IllegalStateException("row has " + r.length + " cells, expected " + width);
				}
			}
			String sample = rows.isEmpty() ? "" : " e.g. " + abbreviate(java.util.Arrays.toString(rows.get(0)));
			if (rows.size() < atLeast) {
				fail(name, "only " + rows.size() + " rows (expected at least " + atLeast + ")" + sample);
			} else {
				System.out.printf("PASS  %-44s %5d rows %6d ms%s%n", name, rows.size(), ms, sample);
			}
		} catch (RuntimeException e) {
			fail(name, e.toString());
		}
	}

	private static void fail(String name, String why) {
		failed++;
		FAILURES.add(name);
		System.out.printf("FAIL  %-44s %s%n", name, abbreviate(why));
	}

	private static String abbreviate(String s) {
		s = s.replace('\n', ' ');
		return s.length() > 160 ? s.substring(0, 160) + "..." : s;
	}

	public static void main(String[] args) {
		System.out.println("RONE live check, Java " + System.getProperty("java.version") + ", " + new java.util.Date());
		check("Reactome (human)", ReactomeSearch::new, HUMAN, 10);
		check("TargetMine (human)", () -> new TargetMineSearch().organism(TargetMineSearch.HUMAN), HUMAN, 10);
		for (Mine mine : InterMineSearchPlugin.MINES) {
			String[] genes = mine.id.equals("humanmine") ? HUMAN
					: mine.id.equals("mousemine") ? MOUSE
					: mine.id.equals("alliancemine-rat") ? RAT
					: mine.id.equals("alliancemine-zebrafish") ? new String[] { "tp53", "egfra" }
					: mine.id.equals("flymine") ? new String[] { "p53", "Egfr" }
					: mine.id.equals("wormmine") ? new String[] { "cep-1", "let-23" }
					: new String[] { "RAD9", "CDC28" };
			// Worm and yeast genes have GO terms but few or no pathways.
			boolean fewPathways = mine.id.equals("wormmine") || mine.id.equals("yeastmine");
			check("InterMine " + mine + " pathways", () -> new InterMineSearch(mine, Query.PATHWAYS), genes,
					fewPathways ? 0 : 5);
			check("InterMine " + mine + " GO", () -> new InterMineSearch(mine, Query.GO), genes, 5);
		}
		for (Species s : Species.values()) {
			String sp = " (" + s.label().toLowerCase() + ")";
			check("Ensembl genes" + sp, () -> new EnsemblSearch(s), genes(s), 2);
			check("UniProt proteins" + sp, () -> new UniProtSearch(s), genes(s), 2);
			check("g:Profiler enrichment" + sp, () -> new GostSearch(s), genes(s), 5);
			check("g:Profiler convert" + sp, () -> new ConvertSearch(s), genes(s), 2);
			check("STRING partners" + sp, () -> new StringPartnersSearch(s), genes(s), 10);
			check("STRING enrichment" + sp, () -> new StringEnrichmentSearch(s), genes(s), 5);
			check("NCBI Gene" + sp, () -> new GeneSearch(s), genes(s), 2);
			check("NCBI GEO" + sp, () -> new GeoSearch(s), genes(s), 2);
		}
		System.out.println(failed == 0 ? "All live checks passed." : failed + " live check(s) failed: " + FAILURES);
		System.exit(failed);
	}
}
