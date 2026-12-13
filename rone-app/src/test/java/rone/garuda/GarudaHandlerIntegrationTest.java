package rone.garuda;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import java.io.File;
import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;

import org.codehaus.jackson.JsonNode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.Isolated;

import jp.sbi.garuda.backend.POJOs.CompatibleGadgetDetails;
import jp.sbi.garuda.backend.net.exception.GarudaConnectionNotInitializedException;
import jp.sbi.garuda.backend.net.exception.NetworkConnectionException;
import jp.sbi.garuda.backend.protocol.c2g.vanilla.request.LoadDataRequest;
import jp.sbi.garuda.backend.protocol.c2g.vanilla.response.ActivateGadgetResponse;
import jp.sbi.garuda.backend.protocol.c2g.vanilla.response.GetCompatibleGadgetListResponse;
import rone.filemanager.ImportSettings;

/**
 * Runs RONE's {@link GarudaHandler} and the real GarudaSDK 2.0 against {@link FakeGarudaCore}.
 * Skipped if port 9000 is in use (for example a real Garuda core is running).
 */
@Isolated
@Timeout(60)
class GarudaHandlerIntegrationTest {

	private static final String SENDER_ID = "0a1b2c3d-sender";
	private static final String SENDER_NAME = "GeneMapper";

	/** Records every listener call in order. */
	static final class Recorder implements GarudaHandler.Listener {
		final List<String> events = new CopyOnWriteArrayList<>();
		final AtomicReference<IncomingDataImporter.Result> lastImport = new AtomicReference<>();
		final AtomicReference<List<CompatibleGadgetDetails>> lastGadgets = new AtomicReference<>();
		volatile boolean acceptImports = true;

		@Override
		public boolean confirmImport(IncomingDataImporter.Request request) {
			events.add("confirm:" + request.senderName());
			return acceptImports;
		}

		@Override
		public void dataImported(IncomingDataImporter.Result result) {
			lastImport.set(result);
			events.add("imported:" + result.tableName());
		}

		@Override
		public void importFailed(IncomingDataImporter.Request request, Exception cause) {
			events.add("importFailed:" + cause.getMessage());
		}

		@Override
		public void activated() {
			events.add("activated");
		}

		@Override
		public void activationFailed(String responseCode) {
			events.add("activationFailed:" + responseCode);
		}

		@Override
		public void compatibleGadgetsFound(List<CompatibleGadgetDetails> gadgets) {
			lastGadgets.set(gadgets);
			events.add("gadgets:" + gadgets.size());
		}

		@Override
		public void discoveryFailed(String message) {
			events.add("discoveryFailed:" + message);
		}
	}

	@TempDir
	Path dir;

	private FakeGarudaCore core;
	private GarudaHandler handler;
	private final Recorder listener = new Recorder();
	private volatile ImportSettings settings = ImportSettings.empty();

	@BeforeEach
	void startCore() throws Exception {
		Assumptions.assumeTrue(FakeGarudaCore.portIsFree(), "port 9000 is in use; skipping Garuda protocol tests");
		core = new FakeGarudaCore();
	}

	@AfterEach
	void stop() throws Exception {
		if (handler != null) {
			handler.close();
		}
		if (core != null) {
			core.close();
		}
	}

	private void connectAndActivate() throws Exception {
		handler = new GarudaHandler(null, listener, () -> settings);
		JsonNode request = core.expect("ActivateGadgetRequest");
		assertThat(request.path("sourceGadgetID").getTextValue()).isEqualTo(GarudaConstants.GARUDA_ID);
		assertThat(request.path("sourceGadgetName").getTextValue()).isEqualTo("RONE");
		ActivateGadgetResponse response = new ActivateGadgetResponse();
		response.getBody().setResult("200");
		core.send(response);
		await().atMost(Duration.ofSeconds(10)).until(() -> listener.events.contains("activated"));
	}

	private LoadDataRequest loadRequest(File file, String format, boolean stream) {
		LoadDataRequest request = new LoadDataRequest();
		request.getBody().setOriginGadgetID(SENDER_ID);
		request.getBody().setOriginGadgetName(SENDER_NAME);
		request.getBody().setData(file.getAbsolutePath());
		request.getBody().setFilename(file.getName());
		request.getBody().setFormat(format);
		request.getBody().setExtension(IncomingDataImporter.extension(file.getName()));
		request.getBody().setIsStream(stream);
		request.getBody().setSourceDeviceID("device-a");
		request.getBody().setTargetDeviceID("device-b");
		return request;
	}

	@Test
	void activatesWithTheCore() throws Exception {
		connectAndActivate();
		assertThat(handler.isActivated()).isTrue();
		assertThat(handler.isConnected()).isTrue();
		assertThat(listener.events).containsExactly("activated");
	}

	@Test
	void reportsFailedActivation() throws Exception {
		handler = new GarudaHandler(null, listener, () -> settings);
		core.expect("ActivateGadgetRequest");
		ActivateGadgetResponse response = new ActivateGadgetResponse();
		response.getBody().setResult("401");
		core.send(response);
		await().atMost(Duration.ofSeconds(10)).until(() -> !listener.events.isEmpty());
		assertThat(listener.events).containsExactly("activationFailed:401");
		assertThat(handler.isConnected()).isFalse();
	}

	@Test
	void importsAFileFromAnUnconfiguredGadgetAfterAsking() throws Exception {
		connectAndActivate();
		Path file = dir.resolve("genes.csv");
		Files.writeString(file, "Gene,Score\nTP53,0.9\nEGFR,0.4\n");
		core.send(loadRequest(file.toFile(), "csv", false));

		JsonNode response = core.expect("LoadDataResponse");
		assertThat(response.path("result").getTextValue()).isEqualTo("200");
		assertThat(response.path("targetGadgetID").getTextValue()).isEqualTo(SENDER_ID);
		assertThat(response.path("targetGadgetName").getTextValue()).isEqualTo(SENDER_NAME);
		assertThat(response.path("sourceGadgetID").getTextValue()).isEqualTo(GarudaConstants.GARUDA_ID);

		assertThat(listener.events).containsExactly("activated", "confirm:GeneMapper", "imported:GeneMapper (csv)");
		IncomingDataImporter.Result result = listener.lastImport.get();
		assertThat(result.data().getHeaders()).containsExactly("Gene", "Score");
		assertThat(result.data().getRowCount()).isEqualTo(2);
	}

	@Test
	void declinedImportIsReportedToTheSender() throws Exception {
		connectAndActivate();
		listener.acceptImports = false;
		Path file = dir.resolve("genes.csv");
		Files.writeString(file, "Gene\nTP53\n");
		core.send(loadRequest(file.toFile(), "csv", false));

		assertThat(core.expect("LoadDataResponse").path("result").getTextValue()).isEqualTo("508");
		assertThat(listener.events).containsExactly("activated", "confirm:GeneMapper");
	}

	@Test
	void configuredGadgetIsImportedWithoutAsking() throws Exception {
		Properties p = new Properties();
		p.load(new StringReader("""
				Garuda.GeneMapper.separator=,
				Garuda.GeneMapper.column_headers=uid, Gene, Score
				Garuda.GeneMapper.skip_header=true
				"""));
		settings = new ImportSettings(p);
		connectAndActivate();
		Path file = dir.resolve("mapped.dat");
		Files.writeString(file, "a,b,c\n1,TP53,0.9\n");
		core.send(loadRequest(file.toFile(), "dat", false));

		assertThat(core.expect("LoadDataResponse").path("result").getTextValue()).isEqualTo("200");
		assertThat(listener.events).containsExactly("activated", "imported:GeneMapper (dat)");
		assertThat(listener.lastImport.get().data().getHeaders()).containsExactly("uid", "Gene", "Score");
		assertThat(listener.lastImport.get().data().getRowCount()).isEqualTo(1);
	}

	@Test
	void geneListTextFileBecomesOneColumn() throws Exception {
		connectAndActivate();
		Path file = dir.resolve("list.txt");
		Files.writeString(file, "TP53\nEGFR\nMYC\n");
		core.send(loadRequest(file.toFile(), "genelist", false));
		assertThat(core.expect("LoadDataResponse").path("result").getTextValue()).isEqualTo("200");
		assertThat(listener.lastImport.get().data().getHeaders()).containsExactly("genelist");
		assertThat(listener.lastImport.get().data().getRowCount()).isEqualTo(3);
	}

	@Test
	void streamsAreRefusedAsIncompatible() throws Exception {
		connectAndActivate();
		LoadDataRequest request = loadRequest(dir.resolve("x.txt").toFile(), "txt", true);
		request.getBody().setData(java.util.Base64.getEncoder().encodeToString("TP53\n".getBytes()));
		core.send(request);
		assertThat(core.expect("LoadDataResponse").path("result").getTextValue()).isEqualTo("508");
		assertThat(listener.events).containsExactly("activated");
	}

	@Test
	void discoveryAsksTheCoreAndReportsGadgets() throws Exception {
		connectAndActivate();
		Path file = dir.resolve("selection.txt");
		Files.writeString(file, "TP53\n");
		handler.discover(file.toFile(), "genelist");

		JsonNode request = core.expect("GetCompatibleGadgetListRequest");
		assertThat(request.path("fileFormat").getTextValue()).isEqualTo("genelist");
		assertThat(request.path("fileExtension").getTextValue()).isEqualTo("txt");

		GetCompatibleGadgetListResponse response = new GetCompatibleGadgetListResponse();
		response.getBody().setResult("200");
		CompatibleGadgetDetails gadget = new CompatibleGadgetDetails();
		gadget.setID("reactome-id");
		gadget.setName("Reactome Pathway Browser");
		response.addGadgetDetails(gadget);
		core.send(response);

		await().atMost(Duration.ofSeconds(10)).until(() -> listener.lastGadgets.get() != null);
		assertThat(listener.lastGadgets.get()).extracting(CompatibleGadgetDetails::getName)
				.containsExactly("Reactome Pathway Browser");
	}

	@Test
	void discoveryReportsNoGadgets() throws Exception {
		connectAndActivate();
		Path file = dir.resolve("selection.txt");
		Files.writeString(file, "TP53\n");
		handler.discover(file.toFile(), "genelist");
		core.expect("GetCompatibleGadgetListRequest");
		GetCompatibleGadgetListResponse response = new GetCompatibleGadgetListResponse();
		response.getBody().setResult("403");
		core.send(response);
		await().atMost(Duration.ofSeconds(10)).until(() -> listener.events.size() > 1);
		assertThat(listener.events.get(1)).startsWith("discoveryFailed:No compatible gadgets");
	}

	@Test
	void discoveryReportsFileNotInOutputList() throws Exception {
		connectAndActivate();
		Path file = dir.resolve("selection.txt");
		Files.writeString(file, "TP53\n");
		handler.discover(file.toFile(), "genelist");
		core.expect("GetCompatibleGadgetListRequest");
		GetCompatibleGadgetListResponse response = new GetCompatibleGadgetListResponse();
		response.getBody().setResult("503");
		core.send(response);
		await().atMost(Duration.ofSeconds(10)).until(() -> listener.events.size() > 1);
		assertThat(listener.events.get(1)).contains("gadget_config.xml");
	}

	@Test
	void discoveryValidatesArguments() throws Exception {
		connectAndActivate();
		Path file = dir.resolve("selection.txt");
		Files.writeString(file, "TP53\n");
		assertThatIllegalArgumentException().isThrownBy(() -> handler.discover(null, "genelist"));
		assertThatIllegalArgumentException().isThrownBy(() -> handler.discover(dir.resolve("missing").toFile(), "genelist"));
		assertThatIllegalArgumentException().isThrownBy(() -> handler.discover(file.toFile(), " "));
	}

	@Test
	void closeDisconnects() throws Exception {
		connectAndActivate();
		handler.close();
		assertThat(handler.isConnected()).isFalse();
		assertThat(core.awaitDisconnect(10)).isTrue();
		handler.close(); // second close is harmless
	}

	@Test
	void ignoresGarbageFromTheCore() throws Exception {
		connectAndActivate();
		core.sendRaw("this is not json");
		core.sendRaw("{\"no\":\"header\"}");
		Path file = dir.resolve("genes.csv");
		Files.writeString(file, "Gene\nTP53\n");
		core.send(loadRequest(file.toFile(), "csv", false));
		assertThat(core.expect("LoadDataResponse").path("result").getTextValue()).isEqualTo("200");
	}

	@Test
	void failsClearlyWhenNoCoreIsRunning() throws Exception {
		core.close();
		core = null;
		assertThatThrownBy(() -> new GarudaHandler(null, listener, () -> settings))
				// The SDK documents GarudaConnectionNotInitializedException, but a refused
				// connection actually surfaces as NetworkConnectionException. RONE catches both.
				.isInstanceOfAny(GarudaConnectionNotInitializedException.class, NetworkConnectionException.class);
	}
}
