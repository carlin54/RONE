package rone.plugins;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;

import com.sun.net.httpserver.HttpServer;

/**
 * A local HTTP server for plugin tests. Each request is recorded; the handler maps a request
 * to a reply. Shared with the plugin modules through rone-plugin-api's test jar.
 */
public final class StubServer implements AutoCloseable {

	/** One recorded request. */
	public static final class Request {
		public final String method;
		public final String path;
		public final String query;
		public final String body;
		public final String contentType;

		Request(String method, String path, String query, String body, String contentType) {
			this.method = method;
			this.path = path;
			this.query = query;
			this.body = body;
			this.contentType = contentType;
		}

		@Override
		public String toString() {
			return method + " " + path + (query == null ? "" : "?" + query) + (body.isEmpty() ? "" : " " + body);
		}
	}

	/** One reply. */
	public static final class Reply {
		final int status;
		final String contentType;
		final String body;

		public Reply(int status, String contentType, String body) {
			this.status = status;
			this.contentType = contentType;
			this.body = body;
		}

		public static Reply json(String body) {
			return new Reply(200, "application/json", body);
		}

		public static Reply text(String body) {
			return new Reply(200, "text/plain; charset=utf-8", body);
		}

		public static Reply status(int status, String body) {
			return new Reply(status, "text/plain", body);
		}
	}

	private final HttpServer mServer;
	private final List<Request> mRequests = new CopyOnWriteArrayList<>();
	private volatile Function<Request, Reply> mHandler = r -> Reply.status(404, "no handler");

	public StubServer() throws IOException {
		mServer = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
		mServer.createContext("/", ex -> {
			String raw = ex.getRequestURI().getRawQuery();
			String query = raw == null ? null : URLDecoder.decode(raw, "UTF-8");
			String body = new String(readAll(ex.getRequestBody()), StandardCharsets.UTF_8);
			Request request = new Request(ex.getRequestMethod(), ex.getRequestURI().getPath(), query, body,
					ex.getRequestHeaders().getFirst("Content-Type"));
			mRequests.add(request);
			Reply reply;
			try {
				reply = mHandler.apply(request);
			} catch (RuntimeException e) {
				reply = Reply.status(500, e.toString());
			}
			byte[] bytes = reply.body.getBytes(StandardCharsets.UTF_8);
			ex.getResponseHeaders().add("Content-Type", reply.contentType);
			ex.sendResponseHeaders(reply.status, bytes.length == 0 ? -1 : bytes.length);
			try (OutputStream out = ex.getResponseBody()) {
				out.write(bytes);
			}
		});
		mServer.start();
	}

	public StubServer handle(Function<Request, Reply> handler) {
		mHandler = handler;
		return this;
	}

	public String url() {
		return "http://127.0.0.1:" + mServer.getAddress().getPort();
	}

	public List<Request> requests() {
		return mRequests;
	}

	/** A client for tests: no retry pause, short timeouts. */
	public static WebClient client() {
		return new WebClient().retryPause(0).maxAttempts(2).connectTimeout(2000).readTimeout(5000);
	}

	/** Reads a recorded live response from doc/live-fixtures (paths are relative to the module). */
	public static String live(String name) throws IOException {
		Path p = Paths.get("../../doc/live-fixtures", name);
		return new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
	}

	private static byte[] readAll(InputStream in) throws IOException {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		byte[] b = new byte[8192];
		int n;
		while ((n = in.read(b)) != -1) {
			out.write(b, 0, n);
		}
		return out.toByteArray();
	}

	@Override
	public void close() {
		mServer.stop(0);
	}
}
