package rone.ui;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import javax.swing.JMenu;

import org.assertj.swing.core.matcher.JButtonMatcher;
import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.JOptionPaneFixture;
import org.junit.jupiter.api.Test;

/** The Help menu and the welcome prompt shown when RONE starts. */
class HelpUiTest extends UiTestBase {

	private JOptionPaneFixture openHelp(String item) {
		window.menuItem("menuHelp").click();
		window.menuItem(item).click();
		return window.optionPane();
	}

	@Test
	void helpIsTheLastMenu() {
		List<String> menus = GuiActionRunner.execute(() -> Arrays.stream(app.getFrame().getJMenuBar().getComponents())
				.map(c -> ((JMenu) c).getText()).collect(Collectors.toList()));
		assertThat(menus).containsExactly("File", "Table", "Plugins", "Help");
	}

	@Test
	void helpStaysLastAfterPluginsReload() {
		GuiActionRunner.execute(() -> app.reloadPlugins());
		List<String> menus = GuiActionRunner.execute(() -> Arrays.stream(app.getFrame().getJMenuBar().getComponents())
				.map(c -> ((JMenu) c).getText()).collect(Collectors.toList()));
		assertThat(menus).containsExactly("File", "Table", "Plugins", "Help");
	}

	@Test
	void userManualAsksBeforeOpeningTheBrowser() {
		JOptionPaneFixture prompt = openHelp("menuHelpManual");
		prompt.requireTitle("RONE User Manual");
		assertThat(opened).isEmpty();
		prompt.button(JButtonMatcher.withText(HelpDialogs.OPEN_MANUAL)).click();
		assertThat(opened).containsExactly(URI.create("https://github.com/carlin54/RONE#readme"));
	}

	@Test
	void closingTheManualPromptOpensNothing() {
		openHelp("menuHelpManual").button(JButtonMatcher.withText(HelpDialogs.CLOSE)).click();
		assertThat(opened).isEmpty();
	}

	@Test
	void aboutNamesTheAuthorAndOpensTheProjectPage() {
		JOptionPaneFixture about = openHelp("menuHelpAbout");
		about.requireTitle("About RONE");
		assertThat(about.target().getMessage().toString()).contains("Author: Carlin R. Connell",
				"https://github.com/carlin54/RONE", "GNU General Public License v3");
		about.button(JButtonMatcher.withText(HelpDialogs.OPEN_PROJECT_PAGE)).click();
		assertThat(opened).containsExactly(URI.create("https://github.com/carlin54/RONE"));
	}

	@Test
	void welcomeShowsAtStartUntilTurnedOff() throws Exception {
		// The window in UiTestBase starts with the welcome turned off; ask for it as at start-up.
		MainWindow.Options withWelcome = options().showWelcome(true);
		MainWindow second = GuiActionRunner.execute(() -> new MainWindow(withWelcome));
		try {
			GuiActionRunner.execute(() -> second.getFrame().setVisible(true));
			GuiActionRunner.execute(() -> javax.swing.SwingUtilities.invokeLater(second::showWelcomeIfWanted));
			JOptionPaneFixture welcome = window.optionPane();
			welcome.requireTitle("Welcome to RONE");
			assertThat(welcome.target().getMessage()).isInstanceOf(javax.swing.JPanel.class);
			welcome.checkBox("welcomeDontShowAgain").check();
			welcome.button(JButtonMatcher.withText(HelpDialogs.OPEN_MANUAL)).click();
			robot.waitForIdle();
			assertThat(opened).containsExactly(URI.create(HelpDialogs.MANUAL_URL));
			assertThat(new String(Files.readAllBytes(home.resolve("settings.properties")), "ISO-8859-1"))
					.contains("welcome.hide=true");

			// Next start: nothing is shown.
			GuiActionRunner.execute(() -> second.showWelcomeIfWanted());
			robot.waitForIdle();
			assertThat(robot.finder().findAll(c -> c instanceof javax.swing.JOptionPane && c.isShowing())).isEmpty();
		} finally {
			GuiActionRunner.execute(() -> second.shutdown());
		}
	}

	@Test
	void welcomeIsStillAvailableFromTheHelpMenu() throws Exception {
		HelpDialogs.setWelcomeHidden(home.resolve("settings.properties"), true);
		JOptionPaneFixture welcome = openHelp("menuHelpWelcome");
		welcome.requireTitle("Welcome to RONE");
		welcome.button(JButtonMatcher.withText(HelpDialogs.CLOSE)).click();
		assertThat(opened).isEmpty();
	}

	@Test
	void aBrowserFailureShowsTheLinkInstead() {
		GuiActionRunner.execute(() -> app.shutdown());
		MainWindow.Options failing = options().browser(uri -> {
			throw new UnsupportedOperationException("no browser here");
		});
		MainWindow broken = GuiActionRunner.execute(() -> new MainWindow(failing));
		try {
			GuiActionRunner.execute(() -> broken.getFrame().setVisible(true));
			org.assertj.swing.fixture.FrameFixture brokenWindow = new org.assertj.swing.fixture.FrameFixture(robot,
					broken.getFrame());
			brokenWindow.menuItem("menuHelp").click();
			brokenWindow.menuItem("menuHelpManual").click();
			brokenWindow.optionPane().button(JButtonMatcher.withText(HelpDialogs.OPEN_MANUAL)).click();
			JOptionPaneFixture warning = brokenWindow.optionPane();
			warning.requireWarningMessage();
			assertThat(warning.target().getMessage().toString()).contains("no browser here", HelpDialogs.MANUAL_URL);
			warning.okButton().click();
		} finally {
			GuiActionRunner.execute(() -> broken.shutdown());
		}
	}
}
