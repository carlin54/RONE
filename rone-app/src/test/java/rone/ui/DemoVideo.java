package rone.ui;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.awt.Color;
import java.awt.Component;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.MouseInfo;
import java.awt.Point;
import java.awt.PointerInfo;
import java.awt.Rectangle;
import java.awt.event.InputEvent;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintWriter;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.util.Properties;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.swing.JComponent;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JWindow;
import javax.swing.SwingUtilities;

import org.assertj.swing.core.matcher.JButtonMatcher;
import org.assertj.swing.data.TableCell;
import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.finder.WindowFinder;
import org.assertj.swing.fixture.FrameFixture;
import org.assertj.swing.fixture.JFileChooserFixture;
import org.assertj.swing.fixture.JOptionPaneFixture;
import org.assertj.swing.fixture.JTableFixture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import jp.sbi.garuda.backend.POJOs.CompatibleGadgetDetails;
import jp.sbi.garuda.backend.protocol.c2g.vanilla.request.LoadDataRequest;
import jp.sbi.garuda.backend.protocol.c2g.vanilla.response.ActivateGadgetResponse;
import jp.sbi.garuda.backend.protocol.c2g.vanilla.response.GetCompatibleGadgetListResponse;
import rone.garuda.FakeGarudaCore;

/**
 * Not a test: drives the real RONE window at human speed for the tutorial video, logging
 * beat start times, the mouse position and clicks to {@code rone.demo/events.log}. Each
 * beat lasts at least as long as its narration (durations from {@code rone.demo.beats}).
 */
@EnabledIfSystemProperty(named = "rone.demo", matches = ".+")
@Timeout(3600)
class DemoVideo extends UiTestBase {

	private static final Path ROOT = Paths.get("..").toAbsolutePath().normalize();

	private HttpServer server;
	private FakeGarudaCore core;
	private PrintWriter log;
	private java.awt.Robot awt;
	private final Properties beats = new Properties();
	private long beatEnd;
	private volatile boolean sampling = true;
	private JWindow backdrop;
	private static final boolean LIVE = Boolean.getBoolean("rone.demo.live");
	/** The capture area in screen pixels: x,y,w,h. */
	private Rectangle region;

	@Override
	protected MainWindow.Options options() {
		try {
			if (!LIVE) {
				startStubServer();
			}
			Path plugins = home.resolve("plugins");
			Files.createDirectories(plugins);
			for (String id : new String[] { "reactome", "targetmine", "percellome", "intermine", "ensembl",
					"uniprot", "gprofiler", "string", "ncbi" }) {
				Path jar = ROOT.resolve("plugins/" + id + "-search/target/" + id + "-plugin-2.0.0.jar");
				Files.copy(jar, plugins.resolve(jar.getFileName()));
			}
			if (!LIVE) {
				core = new FakeGarudaCore();
			}
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
		backdrop = new JWindow();
		backdrop.setFocusableWindowState(false);
		backdrop.setContentPane(new JComponent() {
			@Override
			protected void paintComponent(Graphics g) {
				Graphics2D g2 = (Graphics2D) g;
				g2.setPaint(new GradientPaint(0, 0, new Color(0x1d, 0x2b, 0x3a), getWidth(), getHeight(),
						new Color(0x0f, 0x17, 0x20)));
				g2.fillRect(0, 0, getWidth(), getHeight());
			}
		});
		java.awt.GraphicsConfiguration gc = java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment()
				.getDefaultScreenDevice().getDefaultConfiguration();
		double scale = gc.getDefaultTransform().getScaleX();
		String[] r = System.getProperty("rone.demo.region", "0,0,1920,1080").split(",");
		region = new Rectangle((int) Math.round(Integer.parseInt(r[0]) / scale), (int) Math.round(Integer.parseInt(r[1]) / scale),
				(int) Math.round(Integer.parseInt(r[2]) / scale), (int) Math.round(Integer.parseInt(r[3]) / scale));
		System.out.println("demo scale " + scale + " region " + region);
		backdrop.setBounds(region);
		backdrop.setVisible(true);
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
		liveContext("/humanmine/service/query/results", "intermine-humanmine-pathways-TP53.json");
		liveContext("/ensembl/lookup/symbol/", "ensembl-lookup-symbols.json");
		liveContext("/gprofiler/api/gost/profile/", "gprofiler-gost.json");
		liveContext("/string/api/json/interaction_partners", "string-partners.json");
		liveContext("/uniprot/uniprotkb/search", "uniprot-TP53.tsv");
		server.createContext("/ncbi/", ex -> {
			String q = ex.getRequestURI().getQuery();
			boolean gds = q.contains("db=gds");
			String file = ex.getRequestURI().getPath().contains("esearch")
					? (gds ? "ncbi-esearch-gds-TP53.json" : "ncbi-esearch-gene-TP53.json")
					: (gds ? "ncbi-esummary-gds.json" : "ncbi-esummary-gene.json");
			reply(ex, new String(Files.readAllBytes(ROOT.resolve("doc/live-fixtures/" + file)), StandardCharsets.UTF_8));
		});
		server.start();
		String base = "http://127.0.0.1:" + server.getAddress().getPort();
		System.setProperty("rone.intermine.humanmine.url", base + "/humanmine/service");
		System.setProperty("rone.ensembl.url", base + "/ensembl");
		System.setProperty("rone.gprofiler.url", base + "/gprofiler");
		System.setProperty("rone.string.url", base + "/string");
		System.setProperty("rone.reactome.url", base + "/AnalysisService");
		System.setProperty("rone.targetmine.url", base + "/targetmine/service");
		System.setProperty("rone.uniprot.url", base + "/uniprot");
		System.setProperty("rone.ncbi.url", base + "/ncbi");
	}

	private void liveContext(String path, String file) {
		server.createContext(path, ex -> {
			ex.getRequestBody().readAllBytes();
			reply(ex, new String(Files.readAllBytes(ROOT.resolve("doc/live-fixtures/" + file)), StandardCharsets.UTF_8));
		});
	}

	private static String fixture(String service, String gene) throws IOException {
		Path live = ROOT.resolve("doc/live-fixtures/" + service + "-" + gene + ".json");
		return Files.exists(live) ? new String(Files.readAllBytes(live), StandardCharsets.UTF_8) : null;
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
		sampling = false;
		if (log != null) {
			log.flush();
			log.close();
		}
		if (core != null) {
			core.close();
		}
		if (server != null) {
			server.stop(0);
		}
		if (backdrop != null) {
			GuiActionRunner.execute(() -> backdrop.dispose());
		}
	}

	// ---- pacing and pointer helpers ----

	private synchronized void event(String s) {
		log.println(System.currentTimeMillis() + " " + s);
	}

	private void beat(String id) {
		waitBeat();
		String d = beats.getProperty(id);
		long ms = d == null ? 3000 : (long) (Double.parseDouble(d) * 1000);
		event("beat " + id);
		beatEnd = System.currentTimeMillis() + ms + 500;
	}

	private void waitBeat() {
		long left = beatEnd - System.currentTimeMillis();
		if (left > 0) {
			sleep(left);
		}
	}

	private static void sleep(long ms) {
		try {
			Thread.sleep(ms);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}

	private void glide(Point to) {
		Point from = MouseInfo.getPointerInfo().getLocation();
		double dist = from.distance(to);
		long ms = (long) Math.min(900, 250 + dist * 0.9);
		int steps = (int) Math.max(1, ms / 12);
		for (int i = 1; i <= steps; i++) {
			double t = (double) i / steps;
			double e = t < 0.5 ? 4 * t * t * t : 1 - Math.pow(-2 * t + 2, 3) / 2;
			awt.mouseMove((int) Math.round(from.x + (to.x - from.x) * e), (int) Math.round(from.y + (to.y - from.y) * e));
			sleep(12);
		}
		sleep(120);
	}

	private Point centre(Component c) {
		Point last = null;
		for (int i = 0; i < 40; i++) {
			Point p = GuiActionRunner.execute(() -> {
				if (!c.isShowing()) {
					return null;
				}
				Point l = c.getLocationOnScreen();
				return new Point(l.x + c.getWidth() / 2, l.y + c.getHeight() / 2);
			});
			if (p != null && p.equals(last)) {
				return p;
			}
			last = p;
			sleep(100);
		}
		if (last == null) {
			throw new IllegalStateException("not showing: " + c);
		}
		return last;
	}

	private void go(Component c) {
		Point to = centre(c);
		if (c instanceof javax.swing.JMenuItem) {
			// Move across first, then down, so the pointer stays inside the open menus.
			Point from = MouseInfo.getPointerInfo().getLocation();
			if (Math.abs(from.x - to.x) > 8 && Math.abs(from.y - to.y) > 8) {
				glide(new Point(to.x, from.y));
			}
		}
		glide(to);
	}

	private Point cellCentre(JTable t, int row, int col) {
		return GuiActionRunner.execute(() -> {
			Rectangle r = t.getCellRect(row, col, true);
			Point l = t.getLocationOnScreen();
			return new Point(l.x + r.x + r.width / 2, l.y + r.y + r.height / 2);
		});
	}

	private Point headerCentre(JTable t, int col) {
		return GuiActionRunner.execute(() -> {
			Rectangle r = t.getTableHeader().getHeaderRect(col);
			Point l = t.getTableHeader().getLocationOnScreen();
			return new Point(l.x + r.x + r.width / 2, l.y + r.y + r.height / 2);
		});
	}

	/** Glide to a component, then press and release the left button there. */
	private void press(Component c) {
		go(c);
		click();
	}

	private void click() {
		Point p = MouseInfo.getPointerInfo().getLocation();
		event("click " + p.x + " " + p.y);
		awt.mousePress(InputEvent.BUTTON1_DOWN_MASK);
		sleep(60);
		awt.mouseRelease(InputEvent.BUTTON1_DOWN_MASK);
		robot.waitForIdle();
		sleep(250);
	}

	private void rightClick() {
		Point p = MouseInfo.getPointerInfo().getLocation();
		event("click " + p.x + " " + p.y);
		awt.mousePress(InputEvent.BUTTON3_DOWN_MASK);
		sleep(60);
		awt.mouseRelease(InputEvent.BUTTON3_DOWN_MASK);
		robot.waitForIdle();
		sleep(250);
	}

	private void ctrlClick() {
		awt.keyPress(java.awt.event.KeyEvent.VK_CONTROL);
		click();
		awt.keyRelease(java.awt.event.KeyEvent.VK_CONTROL);
	}

	private void menu(String name) {
		javax.swing.JMenuItem item = window.menuItem(name).target();
		if (item instanceof javax.swing.JMenu && !GuiActionRunner.execute(() -> ((javax.swing.JMenu) item).isTopLevelMenu())) {
			javax.swing.JMenu m = (javax.swing.JMenu) item;
			go(m);
			sleep(450);
			if (!GuiActionRunner.execute(() -> m.isPopupMenuVisible())) {
				click();
			}
			return;
		}
		press(item);
	}

	private void hover(String name, long ms) {
		go(window.menuItem(name).target());
		sleep(ms);
	}

	private void escapeMenus() {
		GuiActionRunner.execute(() -> javax.swing.MenuSelectionManager.defaultManager().clearSelectedPath());
		robot.waitForIdle();
	}

	/** Types one character with the real keyboard, so no window is moved. */
	private void awtType(char ch) {
		int code = java.awt.event.KeyEvent.getExtendedKeyCodeForChar(ch);
		boolean shift = Character.isUpperCase(ch);
		if (shift) {
			awt.keyPress(java.awt.event.KeyEvent.VK_SHIFT);
		}
		awt.keyPress(code);
		awt.keyRelease(code);
		if (shift) {
			awt.keyRelease(java.awt.event.KeyEvent.VK_SHIFT);
		}
		sleep(75);
	}

	private void type(String s) {
		for (char ch : s.toCharArray()) {
			robot.type(ch);
			sleep(70);
		}
	}

	/** Smoothly scrolls a result table down by {@code fraction} of its height, then back. */
	private void scroll(JTable t, double fraction, long ms) {
		JScrollBar bar = GuiActionRunner.execute(() -> {
			JScrollPane sp = (JScrollPane) SwingUtilities.getAncestorOfClass(JScrollPane.class, t);
			return sp.getVerticalScrollBar();
		});
		int max = GuiActionRunner.execute(() -> bar.getMaximum() - bar.getVisibleAmount());
		int target = (int) (max * fraction);
		int steps = (int) (ms / 16);
		for (int i = 1; i <= steps; i++) {
			double tt = (double) i / steps;
			double e = tt < 0.5 ? 2 * tt * tt : 1 - Math.pow(-2 * tt + 2, 2) / 2;
			int v = (int) (target * e);
			GuiActionRunner.execute(() -> bar.setValue(v));
			sleep(16);
		}
	}

	private void scrollTop(JTable t) {
		GuiActionRunner.execute(() -> {
			JScrollPane sp = (JScrollPane) SwingUtilities.getAncestorOfClass(JScrollPane.class, t);
			sp.getVerticalScrollBar().setValue(0);
		});
	}

	private void selectTab(String name) {
		Point p = GuiActionRunner.execute(() -> {
			javax.swing.JTabbedPane tp = window.tabbedPane().target();
			for (int i = 0; i < tp.getTabCount(); i++) {
				if (name.equals(tp.getTitleAt(i))) {
					Rectangle r = tp.getBoundsAt(i);
					Point l = tp.getLocationOnScreen();
					return new Point(l.x + r.x + Math.min(r.width / 2, 60), l.y + r.y + r.height / 2);
				}
			}
			return null;
		});
		if (p != null) {
			glide(p);
			event("click " + p.x + " " + p.y);
		}
		window.tabbedPane().selectTab(name);
		robot.waitForIdle();
		sleep(300);
	}

	private DatabaseTabbedPane.Tab awaitTab(String prefix) {
		await().atMost(Duration.ofSeconds(120)).until(() -> GuiActionRunner.execute(() -> {
			for (DatabaseTabbedPane.Tab t : app.getTabbedPane().getTabs()) {
				if (t.getName().startsWith(prefix) && t.awaitReady(0, TimeUnit.SECONDS)) {
					return true;
				}
			}
			return false;
		}));
		robot.waitForIdle();
		DatabaseTabbedPane.Tab tab = GuiActionRunner.execute(() -> {
			for (DatabaseTabbedPane.Tab t : app.getTabbedPane().getTabs()) {
				if (t.getName().startsWith(prefix)) {
					return t;
				}
			}
			return null;
		});
		// Live searches fill the table after the tab is ready: wait for the first rows to arrive.
		long until = System.currentTimeMillis() + 90000;
		while (System.currentTimeMillis() < until) {
			int rows = GuiActionRunner.execute(() -> {
				java.util.List<Component> found = new java.util.ArrayList<>();
				find(app.getFrame().getContentPane(), JTable.class, found);
				for (Component c : found) {
					if (("table:" + tab.getName()).equals(c.getName())) {
						return ((JTable) c).getRowCount();
					}
				}
				return -1;
			});
			if (rows != 0) {
				break;
			}
			sleep(250);
		}
		sleep(1500);
		return tab;
	}

	private JTable table(String tab) {
		return window.table("table:" + tab).target();
	}

	private void clickCell(String tab, int row, int col) {
		glide(cellCentre(table(tab), row, col));
		click();
	}

	private void clickHeader(String tab, int col) {
		glide(headerCentre(table(tab), col));
		click();
	}

	private void search(String tab, String... path) {
		menu("menuPlugins");
		for (int i = 0; i < path.length; i++) {
			if (i < path.length - 1) {
				hover(path[i], 250);
				window.menuItem(path[i]).click();
			} else {
				menu(path[i]);
			}
		}
	}

	private void exitLater() {
		escapeMenus();
	}

	@Test
	void record() throws Exception {
		Path out = Paths.get(System.getProperty("rone.demo")).toAbsolutePath();
		Files.createDirectories(out);
		try (FileReader r = new FileReader(System.getProperty("rone.demo.beats"))) {
			beats.load(r);
		}
		log = new PrintWriter(Files.newBufferedWriter(out.resolve("events.log")), true);
		awt = new java.awt.Robot();
		Thread sampler = new Thread(() -> {
			while (sampling) {
				PointerInfo pi = MouseInfo.getPointerInfo();
				if (pi != null) {
					event("m " + pi.getLocation().x + " " + pi.getLocation().y);
				}
				sleep(16);
			}
		});
		sampler.setDaemon(true);

		if (!LIVE) {
			core.expect("ActivateGadgetRequest");
			ActivateGadgetResponse activated = new ActivateGadgetResponse();
			activated.getBody().setResult("200");
			core.send(activated);
		}
		java.awt.Rectangle screen = region;
		double scale = GuiActionRunner.execute(() -> app.getFrame().getGraphicsConfiguration().getDefaultTransform().getScaleX());
		GuiActionRunner.execute(() -> {
			app.getFrame().setBounds(screen.x + 20, screen.y + 12, screen.width - 40, screen.height - 24);
			app.getFrame().toFront();
		});
		awt.mouseMove(screen.x + screen.width / 2, screen.y + screen.height / 2);
		robot.waitForIdle();
		sleep(1000);
		sampler.start();
		event("region " + screen.x + " " + screen.y + " " + screen.width + " " + screen.height + " " + scale);
		// A white flash marks the start, to line the log up with the recording.
		JWindow flash = GuiActionRunner.execute(() -> {
			JWindow w = new JWindow();
			w.getContentPane().setBackground(Color.WHITE);
			w.setBounds(screen);
			w.setVisible(true);
			return w;
		});
		robot.waitForIdle();
		event("flash");
		sleep(500);
		GuiActionRunner.execute(() -> flash.dispose());
		event("flashoff");
		sleep(1500);
		GuiActionRunner.execute(() -> app.getFrame().toFront());
		event("start");
		sleep(1500);

		Path examples = Files.createDirectories(home.resolve("examples"));
		File expression = Files.copy(ROOT.resolve("examples/expression.csv"), examples.resolve("expression.csv")).toFile();
		File pathways = Files.copy(ROOT.resolve("examples/pathways.csv"), examples.resolve("pathways.csv")).toFile();

		// ===== Tables =====
		beat("t0");
		GuiActionRunner.execute(() -> SwingUtilities.invokeLater(app::showWelcomeIfWanted));
		JOptionPaneFixture welcome = window.optionPane();
		sleep(2500);
		press(welcome.checkBox("welcomeDontShowAgain").target());
		sleep(700);
		press(welcome.button(JButtonMatcher.withText("Close")).target());
		menu("menuHelp");
		hover("menuHelpManual", 500);
		hover("menuHelpWelcome", 500);
		menu("menuHelpAbout");
		JOptionPaneFixture about = window.optionPane();
		sleep(2200);
		press(about.button(JButtonMatcher.withText("Close")).target());

		beat("t1");
		menu("menuFile");
		menu("menuImport");
		hover("menuImportFromFile", 400);
		menu("menuImportFromFile");
		JFileChooserFixture chooser = org.assertj.swing.finder.JFileChooserFinder.findFileChooser("importFileChooser")
				.withTimeout(10000).using(robot);
		javax.swing.JFileChooser chooserTarget = chooser.target();
		GuiActionRunner.execute(() -> chooserTarget.setCurrentDirectory(examples.toFile()));
		robot.waitForIdle();

		beat("t2");
		sleep(800);
		// Click the file in the list.
		Component fileLabel = GuiActionRunner.execute(() -> {
			java.util.List<Component> found = new java.util.ArrayList<>();
			find(chooserTarget, JTable.class, found);
			find(chooserTarget, javax.swing.JList.class, found);
			return found.isEmpty() ? null : found.get(0);
		});
		if (fileLabel instanceof javax.swing.JList) {
			javax.swing.JList<?> list = (javax.swing.JList<?>) fileLabel;
			int idx = GuiActionRunner.execute(() -> {
				for (int i = 0; i < list.getModel().getSize(); i++) {
					if (list.getModel().getElementAt(i).toString().endsWith("expression.csv")) {
						return i;
					}
				}
				return 0;
			});
			Point p = GuiActionRunner.execute(() -> {
				Rectangle rc = list.getCellBounds(idx, idx);
				Point l = list.getLocationOnScreen();
				return new Point(l.x + rc.x + 40, l.y + rc.y + rc.height / 2);
			});
			glide(p);
			click();
		}
		chooser.selectFile(expression);
		sleep(1500);
		press(chooser.approveButton().target());

		beat("t3");
		JOptionPaneFixture fmt = window.optionPane();
		sleep(1800);
		press(fmt.okButton().target());
		awaitTab("expression.csv");
		glide(cellCentre(table("expression.csv"), 2, 1));

		beat("t4");
		JTableFixture expr = window.table("table:expression.csv");
		glide(headerCentre(table("expression.csv"), 1));
		rightClick();
		sleep(600);
		press(window.menuItem("sort:Sort by Log2FC").target());
		sleep(2000);
		glide(headerCentre(table("expression.csv"), 1));
		rightClick();
		sleep(500);
		press(window.menuItem("sort:Log2FC (↑)").target());
		sleep(1500);

		beat("t5");
		glide(headerCentre(table("expression.csv"), 2));
		rightClick();
		sleep(500);
		org.assertj.swing.fixture.JMenuItemFixture orderBy = null;
		try {
			orderBy = window.menuItem("sort:Order by PValue");
		} catch (Exception notThere) {
			// name differs; just hover the popup
		}
		if (orderBy != null) {
			press(orderBy.target());
			sleep(1500);
			glide(headerCentre(table("expression.csv"), 2));
			rightClick();
			sleep(500);
		}
		try {
			press(window.menuItem("sort:Clear").target());
		} catch (Exception e) {
			escapeMenus();
			expr.tableHeader().showPopupMenuAt(1).menuItem("sort:Clear").click();
		}
		sleep(800);

		beat("t6");
		clickCell("expression.csv", 1, 0);
		sleep(600);
		Point a = cellCentre(table("expression.csv"), 0, 1);
		Point b = cellCentre(table("expression.csv"), 2, 2);
		glide(a);
		event("click " + a.x + " " + a.y);
		awt.mousePress(InputEvent.BUTTON1_DOWN_MASK);
		glide(b);
		awt.mouseRelease(InputEvent.BUTTON1_DOWN_MASK);
		sleep(700);
		glide(cellCentre(table("expression.csv"), 4, 0));
		ctrlClick();
		sleep(700);
		clickHeader("expression.csv", 0);
		sleep(500);

		beat("t7");
		menu("menuFile");
		menu("menuExport");
		hover("menuExportToTable", 500);
		menu("menuExportToTable");
		JOptionPaneFixture nameDialog = window.optionPane();
		sleep(400);
		type("Genes only");
		sleep(400);
		press(nameDialog.okButton().target());
		awaitTab("Genes only");
		selectTab("Genes only");
		sleep(1200);

		beat("t8");
		selectTab("expression.csv");
		menu("menuFile");
		menu("menuExport");
		hover("menuExportToFile", 2500);
		escapeMenus();

		// ===== Plugins =====
		beat("p1");
		clickCell("expression.csv", 1, 0);
		menu("menuPlugins");
		for (String p : new String[] { "plugin:reactome", "plugin:targetmine", "plugin:intermine", "plugin:ensembl",
				"plugin:uniprot", "plugin:gprofiler", "plugin:string", "plugin:ncbi" }) {
			try {
				hover(p, 350);
			} catch (Exception ignore) {
				// keep going
			}
		}
		go(window.menuItem("plugin:reactome").target());

		beat("p2");
		menu("plugin:reactome");
		hover("plugin:reactome:genes", 600);
		menu("plugin:reactome:genes");
		DatabaseTabbedPane.Tab reactome = awaitTab("Reactome");
		sleep(1500);

		beat("p3");
		selectTab(reactome.getName());
		sleep(1000);
		scroll(table(reactome.getName()), 0.5, 5000);
		sleep(1500);
		scroll(table(reactome.getName()), 0.0, 1500);

		beat("p4");
		selectTab("expression.csv");
		clickCell("expression.csv", 0, 0);
		menu("menuPlugins");
		hover("plugin:targetmine", 300);
		menu("plugin:targetmine");
		hover("plugin:targetmine:human", 900);
		try {
			hover("plugin:targetmine:all", 900);
		} catch (Exception ignore) {
			// name differs
		}
		menu("plugin:targetmine:human");
		DatabaseTabbedPane.Tab tm = awaitTab("TargetMine");

		beat("p5");
		selectTab(tm.getName());
		sleep(800);
		scroll(table(tm.getName()), 0.3, 3500);

		beat("p6");
		selectTab("expression.csv");
		clickCell("expression.csv", 0, 0);
		menu("menuPlugins");
		hover("plugin:intermine", 300);
		menu("plugin:intermine");
		for (String m : new String[] { "humanmine", "mousemine", "flymine", "wormmine", "yeastmine" }) {
			try {
				hover("plugin:intermine:" + m, 400);
			} catch (Exception ignore) {
				// skip
			}
		}
		hover("plugin:intermine:humanmine", 300);
		menu("plugin:intermine:humanmine");
		hover("plugin:intermine:humanmine:pathways", 700);
		menu("plugin:intermine:humanmine:pathways");
		DatabaseTabbedPane.Tab hm = awaitTab("HumanMine");
		selectTab(hm.getName());
		sleep(500);
		scroll(table(hm.getName()), 0.3, 2500);

		beat("p7");
		selectTab("expression.csv");
		clickHeader("expression.csv", 0);
		sleep(600);
		menu("menuPlugins");
		hover("plugin:gprofiler", 300);
		menu("plugin:gprofiler");
		hover("plugin:gprofiler:gost", 300);
		menu("plugin:gprofiler:gost");
		hover("plugin:gprofiler:gost:human", 700);
		menu("plugin:gprofiler:gost:human");
		DatabaseTabbedPane.Tab gp = awaitTab("g:Profiler");

		beat("p8");
		selectTab(gp.getName());
		sleep(800);
		scroll(table(gp.getName()), 0.15, 4000);

		beat("p9");
		selectTab("expression.csv");
		clickCell("expression.csv", 0, 0);
		glide(cellCentre(table("expression.csv"), 1, 0));
		ctrlClick();
		menu("menuPlugins");
		hover("plugin:string", 300);
		menu("plugin:string");
		hover("plugin:string:partners", 300);
		menu("plugin:string:partners");
		menu("plugin:string:partners:human");
		DatabaseTabbedPane.Tab st = awaitTab("STRING");
		selectTab(st.getName());
		sleep(500);
		scroll(table(st.getName()), 0.6, 3000);

		beat("p10");
		selectTab("expression.csv");
		clickCell("expression.csv", 0, 0);
		glide(cellCentre(table("expression.csv"), 1, 0));
		ctrlClick();
		menu("menuPlugins");
		hover("plugin:ensembl", 300);
		menu("plugin:ensembl");
		hover("plugin:ensembl:genes", 300);
		menu("plugin:ensembl:genes");
		menu("plugin:ensembl:genes:human");
		DatabaseTabbedPane.Tab en = awaitTab("Ensembl");
		selectTab(en.getName());
		sleep(1500);

		beat("p11");
		selectTab("expression.csv");
		clickCell("expression.csv", 0, 0);
		menu("menuPlugins");
		hover("plugin:uniprot", 300);
		menu("plugin:uniprot");
		hover("plugin:uniprot:proteins", 300);
		menu("plugin:uniprot:proteins");
		menu("plugin:uniprot:proteins:human");
		DatabaseTabbedPane.Tab up = awaitTab("UniProt");
		selectTab(up.getName());
		sleep(2500);
		selectTab("expression.csv");
		clickCell("expression.csv", 0, 0);
		menu("menuPlugins");
		hover("plugin:ncbi", 300);
		menu("plugin:ncbi");
		hover("plugin:ncbi:gene", 300);
		menu("plugin:ncbi:gene");
		menu("plugin:ncbi:gene:human");
		DatabaseTabbedPane.Tab nc = awaitTab("NCBI");
		selectTab(nc.getName());
		sleep(2000);

		beat("p12");
		selectTab("expression.csv");
		clickCell("expression.csv", 0, 0);
		menu("menuPlugins");
		hover("plugin:uniprot", 300);
		menu("plugin:uniprot");
		hover("plugin:uniprot:proteins", 300);
		menu("plugin:uniprot:proteins");
		for (String sp : new String[] { "human", "mouse", "rat", "human" }) {
			try {
				hover("plugin:uniprot:proteins:" + sp, 900);
			} catch (Exception ignore) {
				// skip
			}
		}
		escapeMenus();

		// ===== Join =====
		beat("j1");
		menu("menuFile");
		menu("menuImport");
		menu("menuImportFromFile");
		JFileChooserFixture ch2 = org.assertj.swing.finder.JFileChooserFinder.findFileChooser("importFileChooser")
				.withTimeout(10000).using(robot);
		GuiActionRunner.execute(() -> ch2.target().setCurrentDirectory(examples.toFile()));
		ch2.selectFile(pathways);
		sleep(700);
		press(ch2.approveButton().target());
		JOptionPaneFixture fmt2 = window.optionPane();
		sleep(400);
		press(fmt2.okButton().target());
		awaitTab("pathways.csv");
		selectTab("pathways.csv");
		sleep(800);
		menu("menuTable");
		menu("menuJoinTable");
		FrameFixture dialog = WindowFinder.findFrame("joinDialog").withTimeout(5000).using(robot);
		java.awt.Frame dialogFrame = dialog.target();
		GuiActionRunner.execute(() -> {
			dialogFrame.setLocation(screen.x + (screen.width - dialogFrame.getWidth()) / 2, screen.y + Math.max(0, (screen.height - dialogFrame.getHeight()) / 2));
			dialogFrame.toFront();
		});
		robot.waitForIdle();

		beat("j2");
		go(dialog.comboBox("tableA").target());
		dialog.comboBox("tableA").selectItem("expression.csv");
		sleep(600);
		go(dialog.comboBox("tableB").target());
		dialog.comboBox("tableB").selectItem("pathways.csv");
		sleep(600);

		beat("j3");
		go(dialog.list("tableAExcluded").target());
		dialog.list("tableAExcluded").selectItems("Gene", "Log2FC", "PValue");
		sleep(400);
		go(dialog.button("tableAInclude").target());
		click(dialog, "tableAInclude");
		sleep(500);
		go(dialog.list("tableBExcluded").target());
		dialog.list("tableBExcluded").selectItem("Pathway");
		sleep(400);
		go(dialog.button("tableBInclude").target());
		click(dialog, "tableBInclude");

		beat("j4");
		dialog.comboBox("joinType").selectItem("LEFT INCLUSIVE");
		go(dialog.comboBox("constraintColumnA").target());
		dialog.comboBox("constraintColumnA").selectItem("Gene");
		sleep(400);
		go(dialog.comboBox("constraintColumnB").target());
		dialog.comboBox("constraintColumnB").selectItem("Gene");
		sleep(400);
		go(dialog.button("addConstraint").target());
		click(dialog, "addConstraint");

		beat("j5");
		go(dialog.comboBox("joinType").target());
		click();
		sleep(3500);
		escapeMenus();
		GuiActionRunner.execute(() -> ((javax.swing.JComboBox<?>) dialog.comboBox("joinType").target()).hidePopup());
		dialog.comboBox("joinType").selectItem("LEFT INCLUSIVE");
		sleep(800);

		beat("j6");
		javax.swing.text.JTextComponent nameField = dialog.textBox("newTableName").target();
		go(nameField);
		click();
		GuiActionRunner.execute(() -> {
			nameField.setText("");
			nameField.requestFocusInWindow();
		});
		robot.waitForIdle();
		for (char ch : "Expression with pathways".toCharArray()) {
			awtType(ch);
		}
		sleep(500);
		go(dialog.button("joinTables").target());
		click(dialog, "joinTables");
		awaitTab("Expression with pathways");
		GuiActionRunner.execute(() -> dialogFrame.dispose());

		beat("j7");
		selectTab("Expression with pathways");
		sleep(1200);
		glide(cellCentre(table("Expression with pathways"), 0, 0));
		sleep(800);
		glide(cellCentre(table("Expression with pathways"), 2, 3));
		sleep(1500);

		// ===== Garuda (stand-in core; real footage preferred) =====
		beat("g1");
		clickHeader("Expression with pathways", 0);
		menu("menuFile");
		menu("menuExport");
		menu("menuExportToGaruda");
		hover("menuGaruda:GENELIST_TXT", 800);

		beat("g2");
		menu("menuGaruda:GENELIST_TXT");
		if (!LIVE) {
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
		}
		sleep(2500);
		// Hover down the gadget list Garuda shows on the right of the window.
		Rectangle fr = GuiActionRunner.execute(() -> app.getFrame().getBounds());
		for (int k = 0; k < 4; k++) {
			glide(new Point(fr.x + fr.width - 160, fr.y + 150 + k * 40));
			sleep(500);
		}
		sleep(1200);
		glide(new Point(fr.x + 200, fr.y + fr.height - 120));
		click();
		sleep(1000);
		waitBeat();
		event("end");
		sleep(1500);
		assertThat(reactome).isNotNull();
	}

	private static void find(java.awt.Container c, Class<?> type, java.util.List<Component> found) {
		for (Component k : c.getComponents()) {
			if (type.isInstance(k) && k.isShowing()) {
				found.add(k);
			}
			if (k instanceof java.awt.Container) {
				find((java.awt.Container) k, type, found);
			}
		}
	}

	private void click(FrameFixture dialog, String name) {
		javax.swing.AbstractButton button = dialog.button(name).requireEnabled().target();
		Point p = MouseInfo.getPointerInfo().getLocation();
		event("click " + p.x + " " + p.y);
		GuiActionRunner.execute(() -> {
			button.doClick();
			return null;
		});
		robot.waitForIdle();
	}
}
