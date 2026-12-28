package rone.garuda;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import org.codehaus.jackson.JsonNode;
import org.codehaus.jackson.map.ObjectMapper;

import jp.sbi.garuda.backend.JSON.GarudaProtocolJSONHandler;
import jp.sbi.garuda.backend.protocol.ProtocolStructure;

/**
 * A stand-in for the Garuda core, for tests. It listens on localhost:9000 (the port
 * GarudaSDK 2.0 hard-codes), accepts one gadget, and exchanges the same newline-delimited
 * JSON messages the real core does. Messages are built with the SDK's own protocol classes,
 * so the format matches what the SDK expects.
 *
 * <p>This is not the real core: it does not know about installed gadgets or check
 * gadget_config.xml. It only proves that RONE speaks the protocol correctly.
 */
public final class FakeGarudaCore implements AutoCloseable {

	public static final int PORT = 9000;

	private static final ObjectMapper JSON = new ObjectMapper();

	private final ServerSocket mServer;
	private final BlockingQueue<String> mReceived = new LinkedBlockingQueue<>();
	private volatile Socket mClient;
	private volatile PrintWriter mOut;
	private final Thread mThread;

	public FakeGarudaCore() throws IOException {
		mServer = new ServerSocket();
		mServer.setReuseAddress(true);
		mServer.bind(new java.net.InetSocketAddress(InetAddress.getLoopbackAddress(), PORT));
		mThread = new Thread(this::run, "fake-garuda-core");
		mThread.setDaemon(true);
		mThread.start();
	}

	/** True if nothing else is using port 9000, so the test can run. */
	public static boolean portIsFree() {
		try (ServerSocket probe = new ServerSocket()) {
			probe.setReuseAddress(true);
			probe.bind(new java.net.InetSocketAddress(InetAddress.getLoopbackAddress(), PORT));
			return true;
		} catch (IOException e) {
			return false;
		}
	}

	private void run() {
		try {
			Socket client = mServer.accept();
			mClient = client;
			mOut = new PrintWriter(client.getOutputStream(), true, StandardCharsets.UTF_8);
			BufferedReader in = new BufferedReader(new InputStreamReader(client.getInputStream(), StandardCharsets.UTF_8));
			String line;
			while ((line = in.readLine()) != null) {
				mReceived.add(line);
			}
			mReceived.add("EOF");
		} catch (IOException e) {
			mReceived.add("EOF");
		}
	}

	/** The next message from the gadget, parsed, or fails after 10 seconds. */
	public JsonNode next() throws Exception {
		String line = mReceived.poll(10, TimeUnit.SECONDS);
		if (line == null) {
			throw new AssertionError("The gadget sent nothing within 10 seconds");
		}
		if (line.equals("EOF")) {
			return null;
		}
		return JSON.readTree(line);
	}

	/** The next message, which must have the given header id. */
	public JsonNode expect(String id) throws Exception {
		JsonNode node = next();
		if (node == null) {
			throw new AssertionError("Connection closed while waiting for " + id);
		}
		String actual = node.path("header").path("id").getTextValue();
		if (!id.equals(actual)) {
			throw new AssertionError("Expected " + id + " but got " + node);
		}
		return node.path("body");
	}

	/** True if the gadget closed the connection within the timeout. */
	public boolean awaitDisconnect(long seconds) throws InterruptedException {
		long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(seconds);
		while (System.nanoTime() < end) {
			String line = mReceived.poll(100, TimeUnit.MILLISECONDS);
			if ("EOF".equals(line)) {
				return true;
			}
		}
		return false;
	}

	public void send(ProtocolStructure message) throws Exception {
		sendRaw(GarudaProtocolJSONHandler.getInstance().getJSONFromClass(message));
	}

	public void sendRaw(String line) {
		long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
		while (mOut == null && System.nanoTime() < end) {
			Thread.onSpinWait();
		}
		if (mOut == null) {
			throw new AssertionError("No gadget connected");
		}
		mOut.println(line);
	}

	/** Drops the connection, as the core does when it shuts down. */
	public void disconnect() throws IOException {
		Socket client = mClient;
		if (client != null) {
			client.close();
		}
	}

	@Override
	public void close() throws IOException {
		disconnect();
		mServer.close();
		// The port keeps accepting until a blocked accept() has returned, so wait for that.
		try {
			mThread.join(TimeUnit.SECONDS.toMillis(5));
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}
}
