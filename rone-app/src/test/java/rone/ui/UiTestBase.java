package rone.ui;

import java.awt.GraphicsEnvironment;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.assertj.swing.core.BasicRobot;
import org.assertj.swing.core.Robot;
import org.assertj.swing.edt.FailOnThreadViolationRepaintManager;
import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.FrameFixture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

import rone.filemanager.AppPaths;
import rone.filemanager.Database;

/**
 * Starts a real RONE window (no Garuda, no plugins, a private in-memory database) and
 * drives it with AssertJ Swing. Needs a display: on Linux CI run under {@code xvfb-run}.
 * Without a display the UI tests are skipped, not failed.
 */
@Timeout(120)
abstract class UiTestBase {

	@TempDir
	Path home;

	protected Robot robot;
	protected FrameFixture window;
	protected MainWindow app;
	protected Database database;
	/** Web addresses the app asked to open; no real browser is started in tests. */
	protected final java.util.List<java.net.URI> opened = new java.util.concurrent.CopyOnWriteArrayList<>();

	@BeforeAll
	static void needsDisplay() {
		Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "no display; UI tests skipped");
		FailOnThreadViolationRepaintManager.install();
	}

	@BeforeEach
	void openWindow() throws Exception {
		robot = BasicRobot.robotWithNewAwtHierarchy();
		robot.settings().delayBetweenEvents(50);
		robot.settings().eventPostingDelay(60);
		database = Database.createInMemory();
		app = GuiActionRunner.execute(() -> new MainWindow(options()));
		window = new FrameFixture(robot, app.getFrame());
		window.show(new java.awt.Dimension(900, 560));
	}

	protected MainWindow.Options options() {
		return new MainWindow.Options()
				.paths(new AppPaths(home))
				.database(database)
				.connectToGaruda(false)
				.loadPlugins(false)
				.exitOnClose(false)
				.showWelcome(false)
				.settingsFile(home.resolve("settings.properties"))
				.browser(uri -> opened.add(uri));
	}

	@AfterEach
	void closeWindow() throws Exception {
		if (window != null) {
			window.cleanUp();
		}
		if (app != null) {
			GuiActionRunner.execute(() -> app.shutdown());
		}
		if (database != null) {
			database.close();
		}
	}

	protected File file(String name, String content) throws Exception {
		Path p = home.resolve(name);
		Files.writeString(p, content, StandardCharsets.UTF_8);
		return p.toFile();
	}

	/** Copies a sample file from src/test/resources/data into the test's home folder. */
	protected File sample(String name) throws Exception {
		Path target = home.resolve(name);
		try (var in = UiTestBase.class.getResourceAsStream("/data/" + name)) {
			if (in == null) {
				throw new IllegalStateException("missing test resource /data/" + name);
			}
			Files.copy(in, target);
		}
		return target.toFile();
	}
}
