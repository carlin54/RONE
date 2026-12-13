package rone.filemanager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AppPathsTest {

	@TempDir
	Path home;

	@AfterEach
	void clearProperty() {
		System.clearProperty(AppPaths.HOME_PROPERTY);
	}

	@Test
	void resolvesFilesUnderHome() {
		AppPaths paths = new AppPaths(home);
		assertThat(paths.home()).isEqualTo(home.toAbsolutePath().normalize());
		assertThat(paths.configFile()).isEqualTo(paths.home().resolve("config.txt"));
		assertThat(paths.pluginsDir()).isEqualTo(paths.home().resolve("plugins"));
		assertThat(paths.tempDir()).isEqualTo(paths.home().resolve("temp"));
		assertThat(paths.toString()).contains(paths.home().toString());
	}

	@Test
	void normalisesRelativeHome() {
		AppPaths paths = new AppPaths(home.resolve("a/../b"));
		assertThat(paths.home()).isEqualTo(home.toAbsolutePath().resolve("b"));
	}

	@Test
	void nullHomeRejected() {
		assertThatNullPointerException().isThrownBy(() -> new AppPaths(null));
	}

	@Test
	void currentUsesPropertyThenWorkingDirectory() {
		System.setProperty(AppPaths.HOME_PROPERTY, home.toString());
		assertThat(AppPaths.current().home()).isEqualTo(home.toAbsolutePath().normalize());
		System.setProperty(AppPaths.HOME_PROPERTY, "  ");
		assertThat(AppPaths.current().home()).isEqualTo(Path.of(System.getProperty("user.dir")).toAbsolutePath().normalize());
		System.clearProperty(AppPaths.HOME_PROPERTY);
		assertThat(AppPaths.current().home()).isEqualTo(Path.of(System.getProperty("user.dir")).toAbsolutePath().normalize());
	}

	@Test
	void prepareTempDirCreatesIt() throws Exception {
		AppPaths paths = new AppPaths(home);
		Path dir = paths.prepareTempDir();
		assertThat(dir).isEqualTo(paths.tempDir()).isDirectory();
	}

	@Test
	void prepareTempDirClearsOldFilesButKeepsSubfolders() throws Exception {
		AppPaths paths = new AppPaths(home);
		Files.createDirectories(paths.tempDir().resolve("keep"));
		Files.writeString(paths.tempDir().resolve("old.txt"), "x");
		Files.writeString(paths.tempDir().resolve("keep/inner.txt"), "y");
		paths.prepareTempDir();
		assertThat(paths.tempDir().resolve("old.txt")).doesNotExist();
		assertThat(paths.tempDir().resolve("keep/inner.txt")).exists();
	}

	@Test
	void prepareTempDirFallsBackWhenTempIsAFile() throws Exception {
		AppPaths paths = new AppPaths(home);
		Files.writeString(paths.tempDir(), "I am a file");
		Path dir = paths.prepareTempDir();
		assertThat(dir).isNotEqualTo(paths.tempDir()).isDirectory().isWritable();
		Files.delete(dir);
	}
}
