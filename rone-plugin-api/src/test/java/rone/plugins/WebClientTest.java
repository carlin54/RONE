package rone.plugins;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.HttpServer;

class WebClientTest {

	private HttpServer server;
	private String base;
	private final AtomicInteger calls = new AtomicInteger();
	private final AtomicReference<String> lastAccept = new AtomicReference<>();
	private final AtomicReference<String> lastAgent = new AtomicReference<>();

	@BeforeEach
	void start() throws IOException {
		server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
		server.createContext("/ok", ex -> {
			calls.incrementAndGet();
			lastAccept.set(ex.getRequestHeaders().getFirst("Accept"));
			lastAgent.set(ex.getRequestHeaders().getFirst("User-Agent"));
			send(ex, 200, "application/json; charset=utf-8", "{\"gene\":\"TP53 – p53\"}");
		});
		server.createContext("/missing", ex -> {
			calls.incrementAndGet();
			send(ex, 404, "application/json", "{\"message\":\"not found\"}");
		});
		server.createContext("/flaky", ex -> {
			int n = calls.incrementAndGet();
			if (n < 3) {
				send(ex, 503, "text/plain", "busy");
			} else {
				send(ex, 200, "text/plain", "finally");
			}
		});
		server.createContext("/down", ex -> {
			calls.incrementAndGet();
			send(ex, 500, "text/plain", "broken");
		});
		server.createContext("/echo", ex -> {
			calls.incrementAndGet();
			lastAccept.set(ex.getRequestMethod() + " " + ex.getRequestHeaders().getFirst("Content-Type"));
			byte[] in = readAll(ex.getRequestBody());
			send(ex, 200, "application/json", new String(in, StandardCharsets.UTF_8));
		});
		server.createContext("/flakypost", ex -> {
			int n = calls.incrementAndGet();
			byte[] in = readAll(ex.getRequestBody());
			send(ex, n < 2 ? 503 : 200, "text/plain", n < 2 ? "busy" : new String(in, StandardCharsets.UTF_8));
		});
		server.createContext("/latin1", ex -> send(ex, 200, "text/plain; charset=ISO-8859-1", "café"));
		server.start();
		base = "http://127.0.0.1:" + server.getAddress().getPort();
	}

	private static void send(com.sun.net.httpserver.HttpExchange ex, int status, String type, String body) throws IOException {
		byte[] bytes = body.getBytes(type.contains("ISO-8859-1") ? StandardCharsets.ISO_8859_1 : StandardCharsets.UTF_8);
		ex.getResponseHeaders().add("Content-Type", type);
		ex.sendResponseHeaders(status, bytes.length);
		try (OutputStream out = ex.getResponseBody()) {
			out.write(bytes);
		}
	}

	private static byte[] readAll(java.io.InputStream in) throws IOException {
		java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
		byte[] b = new byte[4096];
		int n;
		while ((n = in.read(b)) != -1) {
			out.write(b, 0, n);
		}
		return out.toByteArray();
	}

	@Test
	void postsABodyWithItsContentType() throws IOException {
		WebClient.Response r = client().post(base + "/echo", "application/json", "{\"query\":[\"TP53\",\"μ\"]}",
				"application/json");
		assertThat(r.getBody()).isEqualTo("{\"query\":[\"TP53\",\"μ\"]}");
		assertThat(lastAccept.get()).isEqualTo("POST application/json");
	}

	@Test
	void postDefaultsToJsonAndAllowsAnEmptyBody() throws IOException {
		assertThat(client().post(base + "/echo", null, null, null).getBody()).isEmpty();
		assertThat(lastAccept.get()).isEqualTo("POST application/json");
	}

	@Test
	void postIsRetriedWithTheSameBody() throws IOException {
		assertThat(client().maxAttempts(3).post(base + "/flakypost", "text/plain", "again", null).getBody())
				.isEqualTo("again");
		assertThat(calls.get()).isEqualTo(2);
	}

	@Test
	void getStillUsesGet() throws IOException {
		client().get(base + "/echo", null);
		assertThat(lastAccept.get()).startsWith("GET");
	}

	@AfterEach
	void stop() {
		server.stop(0);
	}

	private WebClient client() {
		return new WebClient().retryPause(0).connectTimeout(2000).readTimeout(2000);
	}

	@Test
	void getsBodyAndSendsHeaders() throws IOException {
		WebClient.Response r = client().get(base + "/ok", "application/json");
		assertThat(r.isOk()).isTrue();
		assertThat(r.getBody()).isEqualTo("{\"gene\":\"TP53 – p53\"}");
		assertThat(lastAccept.get()).isEqualTo("application/json");
		assertThat(lastAgent.get()).startsWith("RONE/");
		assertThat(r.requireOk()).contains("TP53");
	}

	@Test
	void notFoundIsReturnedNotRetried() throws IOException {
		WebClient.Response r = client().get(base + "/missing", null);
		assertThat(r.isNotFound()).isTrue();
		assertThat(r.getBody()).contains("not found");
		assertThat(calls.get()).isEqualTo(1);
		assertThatThrownBy(r::requireOk).isInstanceOf(IOException.class).hasMessageContaining("HTTP 404").hasMessageContaining("/missing");
	}

	@Test
	void serverErrorsAreRetried() throws IOException {
		WebClient.Response r = client().maxAttempts(3).get(base + "/flaky", null);
		assertThat(r.getBody()).isEqualTo("finally");
		assertThat(calls.get()).isEqualTo(3);
	}

	@Test
	void givesUpAfterMaxAttempts() throws IOException {
		WebClient.Response r = client().maxAttempts(2).get(base + "/down", null);
		assertThat(r.getStatus()).isEqualTo(500);
		assertThat(calls.get()).isEqualTo(2);
	}

	@Test
	void connectionFailureThrowsAfterRetries() {
		server.stop(0);
		assertThatThrownBy(() -> client().maxAttempts(2).get(base + "/ok", null)).isInstanceOf(IOException.class);
	}

	@Test
	void honoursCharset() throws IOException {
		assertThat(client().get(base + "/latin1", null).getBody()).isEqualTo("café");
	}

	@Test
	void charsetParsing() {
		assertThat(WebClient.charsetOf("text/html; charset=\"ISO-8859-1\"")).isEqualTo(StandardCharsets.ISO_8859_1);
		assertThat(WebClient.charsetOf("text/html; charset=bogus-xyz")).isEqualTo(StandardCharsets.UTF_8);
		assertThat(WebClient.charsetOf(null)).isEqualTo(StandardCharsets.UTF_8);
	}

	@Test
	void encode() {
		assertThat(WebClient.encode("TP53 EGFR/x&y")).isEqualTo("TP53%20EGFR%2Fx%26y");
	}

	@Test
	void retryableStatuses() {
		assertThat(WebClient.isRetryable(429)).isTrue();
		assertThat(WebClient.isRetryable(503)).isTrue();
		assertThat(WebClient.isRetryable(404)).isFalse();
		assertThat(WebClient.isRetryable(200)).isFalse();
	}
}
