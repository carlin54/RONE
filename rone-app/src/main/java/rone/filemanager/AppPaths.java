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
package rone.filemanager;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * Where RONE keeps its files. Everything is relative to one home directory: the value of
 * the {@code rone.home} system property if set, otherwise the working directory. Garuda
 * starts gadgets in their install folder, so by default this is the gadget folder.
 *
 * <pre>
 * &lt;home&gt;/config.txt   import settings for data received from other gadgets
 * &lt;home&gt;/plugins/     search plugin zips
 * &lt;home&gt;/temp/        files written for Garuda discovery
 * </pre>
 */
public final class AppPaths {

	public static final String HOME_PROPERTY = "rone.home";
	public static final String CONFIG_FILE_NAME = "config.txt";
	public static final String PLUGINS_DIR_NAME = "plugins";
	public static final String TEMP_DIR_NAME = "temp";

	private final Path mHome;

	public AppPaths(Path home) {
		this.mHome = Objects.requireNonNull(home, "home").toAbsolutePath().normalize();
	}

	/** Paths for the current process, from {@code rone.home} or the working directory. */
	public static AppPaths current() {
		String home = System.getProperty(HOME_PROPERTY);
		if (home == null || home.trim().isEmpty()) {
			home = System.getProperty("user.dir");
		}
		return new AppPaths(Paths.get(home));
	}

	public Path home() {
		return mHome;
	}

	public Path configFile() {
		return mHome.resolve(CONFIG_FILE_NAME);
	}

	public Path pluginsDir() {
		return mHome.resolve(PLUGINS_DIR_NAME);
	}

	public Path tempDir() {
		return mHome.resolve(TEMP_DIR_NAME);
	}

	/**
	 * Makes sure the temp directory exists and is empty of regular files left over from a
	 * previous run. If it cannot be created (for example a read-only install folder) a
	 * directory under the system temp folder is used instead.
	 *
	 * @return the directory to use
	 */
	public Path prepareTempDir() throws IOException {
		Path dir = tempDir();
		try {
			Files.createDirectories(dir);
		} catch (IOException e) {
			return Files.createTempDirectory("rone-");
		}
		if (!Files.isWritable(dir)) {
			return Files.createTempDirectory("rone-");
		}
		try (Stream<Path> files = Files.list(dir)) {
			for (Path file : (Iterable<Path>) files::iterator) {
				if (Files.isRegularFile(file)) {
					Files.deleteIfExists(file);
				}
			}
		}
		return dir;
	}

	@Override
	public String toString() {
		return "AppPaths[" + mHome + "]";
	}
}
