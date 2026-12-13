package rone.ui;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.awt.Rectangle;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.imageio.ImageIO;

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.finder.WindowFinder;
import org.assertj.swing.fixture.FrameFixture;
import org.assertj.swing.fixture.JFileChooserFixture;
import org.assertj.swing.fixture.JTableFixture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import jp.sbi.garuda.backend.POJOs.CompatibleGadgetDetails;
import jp.sbi.garuda.backend.protocol.c2g.vanilla.request.LoadDataRequest;
import jp.sbi.garuda.backend.protocol.c2g.vanilla.response.ActivateGadgetResponse;
import jp.sbi.garuda.backend.protocol.c2g.vanilla.response.GetCompatibleGadgetListResponse;
import rone.filemanager.FileManager.ImportFormat;
import rone.garuda.FakeGarudaCore;

/**
 * Not a test: drives the real RONE window, with the real plugin jars, through the steps
 * the README describes and saves a PNG of each step. Run it with {@code ./build.sh screenshots}
 * (or {@code -Drone.screenshots=docs/images}). Reactome and TargetMine answers are replayed
 * from responses recorded from the live services (docs/live-fixtures), served by a local
 * stub, so the pictures show real data without needing the network.
 */
@EnabledIfSystemProperty(named = "rone.screenshots", matches = ".+")
class ManualScreenshots extends UiTestBase {

	private static final Path ROOT = Paths.get("..").toAbsolutePath().normalize();

	private HttpServer server;
	private FakeGarudaCore core;
	private Path out;

	@Override
	protected MainWindow.Options options() {
		try {
			startStubServer();
			Path plugins = home.resolve("plugins");
			Files.createDirectories(plugins);
			for (String id : new String[] { "reactome", "targetmine", "percellome", "intermine", "ensembl",
					"uniprot", "gprofiler", "string", "ncbi" }) {
				Path jar = ROOT.resolve("plugins/" + id + "-search/target/" + id + "-plugin-2.0.0.jar");
				assertThat(jar).as("build the plugins first (mvn package)").exists();
				Files.copy(jar, plugins.resolve(jar.getFileName()));
			}
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
		try {
			assertThat(FakeGarudaCore.portIsFree()).as("port 9000 must be free (close Garuda)").isTrue();
			core = new FakeGarudaCore();
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
		return super.options().loadPlugins(true).connectToGaruda(true).showWelcome(true);
	}

	private void startStubServer() throws IOException {
		server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/AnalysisService/identifier/", ex -> {
			String gene = ex.getRequestURI().getPath().replaceAll(".*/identifier/", "");
			boolean firstPage = ex.getRequestURI().getQuery().contains("page=1&") || ex.getRequestURI().getQuery().endsWith("page=1");
			reply(ex, firstPage ? fixture("reactome", gene) : null);
		});
		server.createContext("/targetmine/service/query/results", ex -> {
			Matcher m = Pattern.compile("value%3D%22([A-Za-z0-9]+)%22|value=\"([A-Za-z0-9]+)\"")
					.matcher(ex.getRequestURI().getRawQuery() + " " + ex.getRequestURI().getQuery());
			String gene = m.find() ? (m.group(1) != null ? m.group(1) : m.group(2)) : "";
			boolean human = ex.getRequestURI().getQuery().contains("extraValue=\"H. sapiens\"");
			reply(ex, fixture("targetmine", (human ? "human-" : "") + gene));
		});
		// The newer plugins get the responses recorded live, whatever the genes asked.
		liveContext("/humanmine/service/query/results", "intermine-humanmine-pathways-TP53.json");
		liveContext("/ensembl/lookup/symbol/", "ensembl-lookup-symbols.json");
		liveContext("/gprofiler/api/gost/profile/", "gprofiler-gost.json");
		liveContext("/string/api/json/interaction_partners", "string-partners.json");
		server.start();
		String base = "http://127.0.0.1:" + server.getAddress().getPort();
		System.setProperty("rone.intermine.humanmine.url", base + "/humanmine/service");
		System.setProperty("rone.ensembl.url", base + "/ensembl");
		System.setProperty("rone.gprofiler.url", base + "/gprofiler");
		System.setProperty("rone.string.url", base + "/string");
		System.setProperty("rone.reactome.url", base + "/AnalysisService");
		System.setProperty("rone.targetmine.url", base + "/targetmine/service");
	}

	private void liveContext(String path, String file) {
		server.createContext(path, ex -> {
			ex.getRequestBody().readAllBytes();
			reply(ex, new String(Files.readAllBytes(ROOT.resolve("doc/live-fixtures/" + file)), StandardCharsets.UTF_8));
		});
	}

	/** A live recording from docs/live-fixtures, else the trimmed copy the plugin tests use. */
	private static String fixture(String service, String gene) throws IOException {
		Path live = ROOT.resolve("doc/live-fixtures/" + service + "-" + gene + ".json");
		if (Files.exists(live)) {
			return new String(Files.readAllBytes(live), StandardCharsets.UTF_8);
		}
		Path test = ROOT.resolve("plugins/" + service + "-search/src/test/resources/" + service + "/"
				+ gene + (service.equals("reactome") ? "-page1" : "") + ".json");
		return Files.exists(test) ? new String(Files.readAllBytes(test), StandardCharsets.UTF_8) : null;
	}

	private static void reply(HttpExchange ex, String body) throws IOException {
		byte[] bytes = (body == null ? "{\"code\":404}" : body).getBytes(StandardCharsets.UTF_8);
		ex.getResponseHeaders().set("Content-Type", "application/json");
		ex.sendResponseHeaders(body == null ? 404 : 200, bytes.length);
		try (OutputStream os = ex.getResponseBody()) {
			os.write(bytes);
		}
	}

	@AfterEach
	void stopServer() throws IOException {
		if (core != null) {
			core.close();
		}
		if (server != null) {
			server.stop(0);
		}
		System.clearProperty("rone.reactome.url");
		System.clearProperty("rone.targetmine.url");
		for (String p : new String[] { "rone.intermine.humanmine.url", "rone.ensembl.url", "rone.gprofiler.url",
				"rone.string.url" }) {
			System.clearProperty(p);
		}
	}

	/** Saves the smallest rectangle holding every visible window (frames, dialogs, popup menus). */
	private void shoot(String name) throws Exception {
		shoot(name, null);
	}

	/** As {@link #shoot(String)}, but only {@code only} when it is given. */
	private void shoot(String name, Window only) throws Exception {
		robot.waitForIdle();
		Thread.sleep(300);
		Rectangle area = GuiActionRunner.execute(() -> {
			Rectangle r = null;
			for (Window w : Window.getWindows()) {
				if (w.isShowing() && (only == null || w == only)) {
					r = r == null ? w.getBounds() : r.union(w.getBounds());
				}
			}
			return r;
		});
		BufferedImage shot = new java.awt.Robot().createScreenCapture(area);
		// Xvfb has no window manager, so add the thin frame a desktop would draw.
		BufferedImage image = new BufferedImage(shot.getWidth() + 2, shot.getHeight() + 2, BufferedImage.TYPE_INT_RGB);
		java.awt.Graphics2D g = image.createGraphics();
		g.setColor(new java.awt.Color(0x99, 0x99, 0x99));
		g.fillRect(0, 0, image.getWidth(), image.getHeight());
		g.drawImage(shot, 1, 1, null);
		g.dispose();
		File file = out.resolve(name + ".png").toFile();
		ImageIO.write(image, "png", file);
		System.out.println("screenshot " + file);
	}

	private JFileChooserFixture chooser(String name) {
		return org.assertj.swing.finder.JFileChooserFinder.findFileChooser(name).withTimeout(10000).using(robot);
	}

	private DatabaseTabbedPane.Tab awaitTab(String name) {
		await().atMost(Duration.ofSeconds(20))
				.until(() -> {
					DatabaseTabbedPane.Tab t = GuiActionRunner.execute(() -> app.getTabbedPane().getTab(name));
					return t != null && t.awaitReady(1, TimeUnit.SECONDS);
				});
		robot.waitForIdle();
		return GuiActionRunner.execute(() -> app.getTabbedPane().getTab(name));
	}

	@Test
	void tour() throws Exception {
		out = Paths.get(System.getProperty("rone.screenshots")).toAbsolutePath();
		Files.createDirectories(out);
		core.expect("ActivateGadgetRequest");
		ActivateGadgetResponse activated = new ActivateGadgetResponse();
		activated.getBody().setResult("200");
		core.send(activated);
		GuiActionRunner.execute(() -> app.getFrame().setLocation(0, 0));
		window.resizeTo(new java.awt.Dimension(1120, 600));
		shoot("01-main-window");

		// The welcome prompt shown when RONE starts, and the Help menu.
		GuiActionRunner.execute(() -> javax.swing.SwingUtilities.invokeLater(app::showWelcomeIfWanted));
		org.assertj.swing.fixture.JOptionPaneFixture welcome = window.optionPane();
		javax.swing.JOptionPane welcomePane = welcome.target();
		GuiActionRunner.execute(() -> welcomePane.getTopLevelAncestor().setLocation(200, 120));
		shoot("01a-welcome", javax.swing.SwingUtilities.getWindowAncestor(welcomePane));
		welcome.button(org.assertj.swing.core.matcher.JButtonMatcher.withText("Close")).click();
		window.menuItem("menuHelp").click();
		shoot("01b-help-menu");
		window.menuItem("menuHelpAbout").click();
		org.assertj.swing.fixture.JOptionPaneFixture about = window.optionPane();
		javax.swing.JOptionPane aboutPane = about.target();
		GuiActionRunner.execute(() -> aboutPane.getTopLevelAncestor().setLocation(200, 120));
		shoot("01c-about", javax.swing.SwingUtilities.getWindowAncestor(aboutPane));
		about.button(org.assertj.swing.core.matcher.JButtonMatcher.withText("Close")).click();

		// Import a CSV through the menu.
		Path examples = Files.createDirectories(home.resolve("examples"));
		File expression = Files.move(sample("expression.csv").toPath(), examples.resolve("expression.csv")).toFile();
		File pathways = Files.move(sample("pathways.csv").toPath(), examples.resolve("pathways.csv")).toFile();
		window.menuItem("menuFile").click();
		window.menuItem("menuImport").click();
		shoot("02-file-import-menu");
		window.menuItem("menuImportFromFile").click();
		JFileChooserFixture chooser = chooser("importFileChooser");
		javax.swing.JFileChooser chooserTarget = chooser.target();
		GuiActionRunner.execute(() -> javax.swing.SwingUtilities.getWindowAncestor(chooserTarget).setLocation(40, 40));
		GuiActionRunner.execute(() -> chooserTarget.setCurrentDirectory(examples.toFile()));
		chooser.selectFile(expression);
		shoot("03-choose-file", javax.swing.SwingUtilities.getWindowAncestor(chooserTarget));
		chooser.approve();
		javax.swing.JOptionPane pane = window.optionPane().target();
		GuiActionRunner.execute(() -> pane.getTopLevelAncestor().setLocation(300, 200));
		shoot("04-file-type", javax.swing.SwingUtilities.getWindowAncestor(pane));
		window.optionPane().okButton().click();
		awaitTab("expression.csv");
		GuiActionRunner.execute(() -> app.importFile(pathways, ImportFormat.CSV)).awaitReady(10, TimeUnit.SECONDS);
		window.tabbedPane().selectTab("expression.csv");
		shoot("05-imported-table");

		// Sort by a column, then descending, then clear.
		JTableFixture expressionTable = window.table("table:expression.csv");
		org.assertj.swing.fixture.JPopupMenuFixture sortMenu = expressionTable.tableHeader().showPopupMenuAt(1);
		shoot("05a-sort-menu");
		sortMenu.menuItem("sort:Sort by Log2FC").click();
		expressionTable.tableHeader().showPopupMenuAt(1).menuItem("sort:Log2FC (↑)").click();
		shoot("05b-sorted-descending");
		expressionTable.tableHeader().showPopupMenuAt(1).menuItem("sort:Clear").click();

		// Copy the Gene column into a new table.
		expressionTable.tableHeader().clickColumn(0);
		window.menuItem("menuFile").click();
		window.menuItem("menuExport").click();
		shoot("05c-export-menu");
		window.menuItem("menuExportToTable").click();
		org.assertj.swing.fixture.JOptionPaneFixture nameDialog = window.optionPane();
		nameDialog.textBox().enterText("Genes only");
		javax.swing.JOptionPane namePane = nameDialog.target();
		GuiActionRunner.execute(() -> namePane.getTopLevelAncestor().setLocation(300, 200));
		shoot("05d-export-to-table-name");
		nameDialog.okButton().click();
		awaitTab("Genes only");
		window.tabbedPane().selectTab("Genes only");
		shoot("05e-new-table");
		window.tabbedPane().selectTab("expression.csv");

		// Select genes and search Reactome.
		JTableFixture table = window.table("table:expression.csv");
		table.selectRows(1);
		table.cell(org.assertj.swing.data.TableCell.row(1).column(0)).click();
		window.menuItem("menuPlugins").click();
		window.menuItem("plugin:reactome").click();
		shoot("06-plugins-reactome-menu");
		window.menuItem("plugin:reactome:genes").click();
		DatabaseTabbedPane.Tab reactome = awaitReactomeOrTargetMine("Reactome");
		window.tabbedPane().selectTab(reactome.getName());
		shoot("07-reactome-results");

		// TargetMine for TP53.
		window.tabbedPane().selectTab("expression.csv");
		window.table("table:expression.csv").cell(org.assertj.swing.data.TableCell.row(0).column(0)).click();
		window.menuItem("menuPlugins").click();
		window.menuItem("plugin:targetmine").click();
		shoot("08a-plugins-targetmine-menu");
		window.menuItem("plugin:targetmine:human").click();
		window.tabbedPane().selectTab(awaitReactomeOrTargetMine("TargetMine").getName());
		shoot("08-targetmine-results");

		// The whole Plugins menu, and InterMine's per-mine submenus.
		window.tabbedPane().selectTab("expression.csv");
		JTableFixture genes = window.table("table:expression.csv");
		genes.cell(org.assertj.swing.data.TableCell.row(0).column(0)).click();
		window.menuItem("menuPlugins").click();
		shoot("08b-plugins-menu");
		window.menuItem("plugin:intermine").click();
		window.menuItem("plugin:intermine:humanmine").click();
		shoot("08c-intermine-menu");
		window.menuItem("plugin:intermine:humanmine:pathways").click();
		window.tabbedPane().selectTab(awaitReactomeOrTargetMine("HumanMine").getName());
		shoot("08d-humanmine-results");

		// g:Profiler enrichment of the whole Gene column.
		window.tabbedPane().selectTab("expression.csv");
		window.table("table:expression.csv").tableHeader().clickColumn(0);
		window.menuItem("menuPlugins").click();
		window.menuItem("plugin:gprofiler").click();
		window.menuItem("plugin:gprofiler:gost").click();
		shoot("08e-gprofiler-menu");
		window.menuItem("plugin:gprofiler:gost:human").click();
		window.tabbedPane().selectTab(awaitReactomeOrTargetMine("g:Profiler").getName());
		shoot("08f-gprofiler-results");

		// STRING partners and Ensembl IDs for TP53 and EGFR.
		window.tabbedPane().selectTab("expression.csv");
		window.table("table:expression.csv").selectCells(org.assertj.swing.data.TableCell.row(0).column(0),
				org.assertj.swing.data.TableCell.row(1).column(0));
		window.menuItem("menuPlugins").click();
		window.menuItem("plugin:string").click();
		window.menuItem("plugin:string:partners").click();
		window.menuItem("plugin:string:partners:human").click();
		window.tabbedPane().selectTab(awaitReactomeOrTargetMine("STRING").getName());
		shoot("08g-string-partners");
		window.tabbedPane().selectTab("expression.csv");
		window.table("table:expression.csv").selectCells(org.assertj.swing.data.TableCell.row(0).column(0),
				org.assertj.swing.data.TableCell.row(1).column(0));
		window.menuItem("menuPlugins").click();
		window.menuItem("plugin:ensembl").click();
		window.menuItem("plugin:ensembl:genes").click();
		window.menuItem("plugin:ensembl:genes:human").click();
		window.tabbedPane().selectTab(awaitReactomeOrTargetMine("Ensembl").getName());
		shoot("08h-ensembl-results");

		// Join expression with pathways.
		window.menuItem("menuTable").click();
		window.menuItem("menuJoinTable").click();
		FrameFixture dialog = WindowFinder.findFrame("joinDialog").withTimeout(5000).using(robot);
		java.awt.Frame dialogFrame = dialog.target();
		GuiActionRunner.execute(() -> dialogFrame.setLocation(1140, 0));
		dialog.comboBox("tableA").selectItem("expression.csv");
		dialog.comboBox("tableB").selectItem("pathways.csv");
		dialog.list("tableAExcluded").selectItems("Gene", "Log2FC", "PValue");
		click(dialog, "tableAInclude");
		dialog.list("tableBExcluded").selectItem("Pathway");
		click(dialog, "tableBInclude");
		dialog.comboBox("joinType").selectItem("LEFT INCLUSIVE");
		dialog.comboBox("constraintColumnA").selectItem("Gene");
		dialog.comboBox("constraintColumnB").selectItem("Gene");
		click(dialog, "addConstraint");
		dialog.textBox("newTableName").deleteText().enterText("Expression with pathways");
		shoot("09-join-dialog", dialogFrame);
		click(dialog, "joinTables");
		awaitTab("Expression with pathways");
		GuiActionRunner.execute(() -> dialogFrame.dispose());
		window.tabbedPane().selectTab("Expression with pathways");
		shoot("10-join-result");

		// Send the Gene column of the joined table to another gadget.
		window.table("table:Expression with pathways").tableHeader().clickColumn(0);
		window.menuItem("menuFile").click();
		window.menuItem("menuExport").click();
		window.menuItem("menuExportToGaruda").click();
		shoot("11-export-to-garuda-menu");

		// Send the Gene column to Garuda: RONE asks the core which gadgets accept a gene list.
		window.menuItem("menuGaruda:GENELIST_TXT").click();
		core.expect("GetCompatibleGadgetListRequest");
		GetCompatibleGadgetListResponse list = new GetCompatibleGadgetListResponse();
		list.getBody().setResult("200");
		for (String name : new String[] { "Reactome Pathways Browser", "Enrichr", "PANTHER", "KEGG Translator",
				"Gene ID Converter" }) {
			CompatibleGadgetDetails gadget = new CompatibleGadgetDetails();
			gadget.setID(java.util.UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8)).toString());
			gadget.setName(name);
			list.addGadgetDetails(gadget);
		}
		core.send(list);
		Thread.sleep(1500);
		shoot("12-send-to-gadget");
		// Clicking outside the Garuda panel should close it, as in other gadgets.
		robot.click(app.getFrame(), new java.awt.Point(200, 400));
		robot.waitForIdle();
		Thread.sleep(800);
		assertThat(GuiActionRunner.execute(() -> app.getFrame().getGlassPane().isVisible())).isFalse();

		// Another gadget sends RONE a table it has no import setting for: RONE asks first.
		Path incoming = Files.createDirectories(Paths.get(System.getProperty("java.io.tmpdir"), "GeneIDConverter"))
				.resolve("converted_ids.csv");
		Files.write(incoming, ("Symbol,Ensembl,Entrez\nTP53,ENSG00000141510,7157\nEGFR,ENSG00000146648,1956\n"
				+ "BRCA1,ENSG00000012048,672\nMYC,ENSG00000136997,4609\nKRAS,ENSG00000133703,3845\n")
				.getBytes(StandardCharsets.UTF_8));
		LoadDataRequest load = new LoadDataRequest();
		load.getBody().setOriginGadgetID("example-gene-id-converter");
		load.getBody().setOriginGadgetName("Gene ID Converter");
		load.getBody().setData(incoming.toString());
		load.getBody().setFilename(incoming.getFileName().toString());
		load.getBody().setFormat("csv");
		load.getBody().setExtension("csv");
		load.getBody().setIsStream(false);
		core.send(load);
		org.assertj.swing.fixture.JOptionPaneFixture confirm = window.optionPane(org.assertj.swing.timing.Timeout.timeout(10000));
		javax.swing.JOptionPane confirmPane = confirm.target();
		GuiActionRunner.execute(() -> confirmPane.getTopLevelAncestor().setLocation(300, 200));
		shoot("13-receive-from-gadget");
		confirm.button(org.assertj.swing.core.matcher.JButtonMatcher.withText("Continue")).click();
		core.expect("LoadDataResponse");
		DatabaseTabbedPane.Tab received = awaitReactomeOrTargetMine("Gene ID Converter");
		window.tabbedPane().selectTab(received.getName());
		shoot("14-received-table");
		assertThat(reactome).isNotNull();
	}

	/** Waits for a finished tab whose name starts with {@code prefix}. */
	private DatabaseTabbedPane.Tab awaitReactomeOrTargetMine(String prefix) {
		await().atMost(Duration.ofSeconds(30)).until(() -> GuiActionRunner.execute(() -> {
			for (DatabaseTabbedPane.Tab t : app.getTabbedPane().getTabs()) {
				if (t.getName().startsWith(prefix) && t.awaitReady(0, TimeUnit.SECONDS)) {
					return true;
				}
			}
			return false;
		}));
		robot.waitForIdle();
		return GuiActionRunner.execute(() -> {
			for (DatabaseTabbedPane.Tab t : app.getTabbedPane().getTabs()) {
				if (t.getName().startsWith(prefix)) {
					return t;
				}
			}
			return null;
		});
	}

	private void click(FrameFixture dialog, String name) {
		javax.swing.AbstractButton button = dialog.button(name).requireEnabled().target();
		GuiActionRunner.execute(() -> {
			button.doClick();
			return null;
		});
		robot.waitForIdle();
	}
}
