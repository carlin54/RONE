package rone.garuda;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import rone.filemanager.ImportSettings;

/** The import decision logic, without a Garuda core. */
class GarudaHandlerTest {

	@TempDir
	Path dir;

	private final GarudaHandler.Listener listener = mock(GarudaHandler.Listener.class);

	private IncomingDataImporter.Request request(String name, String content) throws IOException {
		Path file = dir.resolve(name);
		Files.writeString(file, content);
		return new IncomingDataImporter.Request(file.toFile(), "id", "Sender", name, "csv");
	}

	@Test
	void importsWhenUserAgrees() throws Exception {
		IncomingDataImporter.Request r = request("a.csv", "A\n1\n");
		when(listener.confirmImport(r)).thenReturn(true);
		assertThat(GarudaHandler.handleIncomingFile(new IncomingDataImporter(ImportSettings.empty()), r, listener)).isTrue();
		verify(listener).dataImported(any());
		verify(listener, never()).importFailed(any(), any());
	}

	@Test
	void skipsWhenUserDeclines() throws Exception {
		IncomingDataImporter.Request r = request("a.csv", "A\n1\n");
		when(listener.confirmImport(r)).thenReturn(false);
		assertThat(GarudaHandler.handleIncomingFile(new IncomingDataImporter(ImportSettings.empty()), r, listener)).isFalse();
		verify(listener, never()).dataImported(any());
		verify(listener, never()).importFailed(any(), any());
	}

	@Test
	void reportsReadErrors() throws Exception {
		IncomingDataImporter.Request r = request("a.csv", "A\n1\n");
		Files.delete(r.file().toPath());
		when(listener.confirmImport(r)).thenReturn(true);
		assertThat(GarudaHandler.handleIncomingFile(new IncomingDataImporter(ImportSettings.empty()), r, listener)).isFalse();
		verify(listener).importFailed(eq(r), any(IOException.class));
	}

	@Test
	void reportsUnexpectedErrorsInsteadOfThrowing() throws Exception {
		IncomingDataImporter.Request r = request("a.csv", "A\n1\n");
		when(listener.confirmImport(r)).thenReturn(true);
		org.mockito.Mockito.doThrow(new IllegalStateException("boom")).when(listener).dataImported(any());
		assertThat(GarudaHandler.handleIncomingFile(new IncomingDataImporter(ImportSettings.empty()), r, listener)).isFalse();
		verify(listener).importFailed(eq(r), any(IllegalStateException.class));
	}
}
