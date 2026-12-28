package rone.ui;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class MainWindowSmokeUiTest extends UiTestBase {

	@Test
	void opensWithMenus() {
		window.requireVisible();
		window.requireTitle("RONE");
		assertThat(window.menuItem("menuFile").target().getText()).isEqualTo("File");
		assertThat(window.menuItem("menuTable").target().getText()).isEqualTo("Table");
		assertThat(window.menuItem("menuPlugins").target().getText()).isEqualTo("Plugins");
		window.menuItem("menuNoPlugins").requireDisabled();
		assertThat(app.getTabbedPane().getTabs()).isEmpty();
	}

	@Test
	void windowUsesTheRoneLogo() {
		assertThat(window.target().getIconImages()).hasSize(Icons.APP_ICON_SIZES.length);
	}
}
