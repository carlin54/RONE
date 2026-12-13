package rone.ui;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class HelpDialogsTest {

	@TempDir
	Path dir;

	@Test
	void messagesNameTheAuthorAndTheManual() {
		assertThat(HelpDialogs.MANUAL_URL).isEqualTo("https://github.com/carlin54/RONE#readme");
		assertThat(HelpDialogs.welcomeMessage()).contains("Carlin R. Connell", HelpDialogs.MANUAL_URL, "Help");
		assertThat(HelpDialogs.aboutMessage()).contains("Carlin R. Connell", "https://github.com/carlin54/RONE",
				"GNU General Public License v3", "GarudaSDK 2.0");
		assertThat(HelpDialogs.manualMessage()).contains(HelpDialogs.MANUAL_URL);
	}

	@Test
	void versionComesFromTheBuild() {
		assertThat(HelpDialogs.version()).matches("\\d+\\.\\d+\\.\\d+.*");
		assertThat(HelpDialogs.welcomeMessage()).startsWith("Welcome to RONE " + HelpDialogs.version());
	}

	@Test
	void welcomeIsWantedUntilHidden() throws Exception {
		Path file = dir.resolve("sub/settings.properties");
		assertThat(HelpDialogs.welcomeWanted(file)).isTrue();
		HelpDialogs.setWelcomeHidden(file, true);
		assertThat(HelpDialogs.welcomeWanted(file)).isFalse();
		HelpDialogs.setWelcomeHidden(file, false);
		assertThat(HelpDialogs.welcomeWanted(file)).isTrue();
	}

	@Test
	void otherSettingsAreKept() throws Exception {
		Path file = dir.resolve("settings.properties");
		Files.write(file, "other=1\n".getBytes(StandardCharsets.ISO_8859_1));
		HelpDialogs.setWelcomeHidden(file, true);
		assertThat(new String(Files.readAllBytes(file), StandardCharsets.ISO_8859_1)).contains("other=1", "welcome.hide=true");
	}

	@Test
	void aDamagedOrMissingFileStillShowsTheWelcome() throws Exception {
		assertThat(HelpDialogs.welcomeWanted(null)).isTrue();
		Path file = dir.resolve("settings.properties");
		Files.write(file, "welcome.hide=\\u00zz\n".getBytes(StandardCharsets.ISO_8859_1));
		assertThat(HelpDialogs.welcomeWanted(file)).isTrue();
		assertThat(HelpDialogs.welcomeWanted(dir)).isTrue();
	}

	@Test
	void defaultSettingsLiveInTheUsersHome() {
		assertThat(HelpDialogs.defaultSettingsFile().toString())
				.startsWith(System.getProperty("user.home")).endsWith("settings.properties").contains(".rone");
	}
}
