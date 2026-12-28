package rone.app;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;

import org.junit.jupiter.api.Test;

/** Fails when the zip in download/ is replaced without updating the README (./build.sh release does both). */
class DownloadChecksumTest {

	private static final Path ROOT = Paths.get("..");

	@Test
	void readmeListsTheSha256OfTheZipInDownload() throws Exception {
		byte[] zip = Files.readAllBytes(ROOT.resolve("download/619b7ead-7275-41f3-b130-604bdb743946.zip"));
		String sha256 = String.format("%064x", new BigInteger(1, MessageDigest.getInstance("SHA-256").digest(zip)));
		String readme = new String(Files.readAllBytes(ROOT.resolve("README.md")), StandardCharsets.UTF_8);
		assertThat(readme).contains("SHA-256: `" + sha256 + "`");
	}
}
