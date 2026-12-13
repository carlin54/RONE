package rone.app;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import rone.filemanager.AppPaths;

class SelfTestTest {

	@TempDir
	Path home;

	private String run(AppPaths paths, int expectedFailures) {
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		int failures = SelfTest.run(paths, new PrintStream(bytes, true));
		String out = new String(bytes.toByteArray(), StandardCharsets.UTF_8);
		assertThat(failures).as(out).isEqualTo(expectedFailures);
		return out;
	}

	@Test
	void passesOnAnEmptyHome() {
		String out = run(new AppPaths(home), 0);
		assertThat(out).contains("OK   GarudaSDK on the class path")
				.contains("config.txt: none (optional)")
				.contains("no plugins folder (optional)")
				.contains("INNER=1")
				.contains("All checks passed.");
	}

	@Test
	void readsAConfigFileAndAnEmptyPluginsFolder() throws IOException {
		Files.write(home.resolve("config.txt"), "Garuda.x.separator=,\n".getBytes(StandardCharsets.UTF_8));
		Files.createDirectory(home.resolve("plugins"));
		String out = run(new AppPaths(home), 0);
		assertThat(out).contains("config.txt: read").contains("started [], menus []");
	}

	@Test
	void reportsABrokenPluginJar() throws IOException {
		Files.createDirectory(home.resolve("plugins"));
		Files.write(home.resolve("plugins/broken-plugin.jar"), new byte[] { 1, 2, 3 });
		String out = run(new AppPaths(home), 0);
		// PF4J skips a jar it cannot read rather than failing, so the self-test still passes;
		// what matters is that a bad jar never stops RONE starting.
		assertThat(out).contains("OK   plugins");
	}

	/** Garuda 1.4 ships a Java 8 runtime, so every class RONE compiles must be class version 52. */
	@Test
	void everyMainClassTargetsJava8() throws IOException {
		Path classes = Paths.get("target", "classes");
		List<String> wrong = new ArrayList<>();
		try (Stream<Path> files = Files.walk(classes)) {
			for (Path file : (Iterable<Path>) files.filter(p -> p.toString().endsWith(".class"))::iterator) {
				try (InputStream in = Files.newInputStream(file); DataInputStream data = new DataInputStream(in)) {
					data.readInt();
					data.readUnsignedShort();
					int major = data.readUnsignedShort();
					if (major != 52) {
						wrong.add(classes.relativize(file) + " is " + major);
					}
				}
			}
		}
		assertThat(wrong).isEmpty();
	}
}
