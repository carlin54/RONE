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
package rone.plugins;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UnsupportedEncodingException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;

/**
 * A small HTTP GET client for search plugins, so plugins do not each re-implement
 * timeouts, retries and error handling. Uses only the JDK.
 *
 * <ul>
 * <li>Connect and read timeouts default to 15 and 60 seconds.</li>
 * <li>Network errors and 5xx/429 answers are retried with a growing pause.</li>
 * <li>A 404 is not an error: {@link Response#isNotFound()} lets a plugin treat
 *     "unknown gene" as "no rows".</li>
 * </ul>
 */
public class WebClient {

	/** What a server sent back. */
	public static final class Response {
		private final int mStatus;
		private final String mBody;
		private final String mUrl;

		public Response(String url, int status, String body) {
			this.mUrl = url;
			this.mStatus = status;
			this.mBody = body == null ? "" : body;
		}

		public int getStatus() {
			return mStatus;
		}

		public String getBody() {
			return mBody;
		}

		public String getUrl() {
			return mUrl;
		}

		public boolean isOk() {
			return mStatus >= 200 && mStatus < 300;
		}

		public boolean isNotFound() {
			return mStatus == 404;
		}

		/** The body if the request succeeded, otherwise an exception naming the URL and status. */
		public String requireOk() throws IOException {
			if (!isOk()) {
				throw new IOException("HTTP " + mStatus + " from " + mUrl + summary());
			}
			return mBody;
		}

		private String summary() {
			String text = mBody.trim();
			if (text.isEmpty()) {
				return "";
			}
			return ": " + (text.length() > 200 ? text.substring(0, 200) + "..." : text);
		}
	}

	public static final String USER_AGENT = "RONE/2.0 (Garuda gadget; https://github.com/carlin54/RONE)";

	private int mConnectTimeoutMillis = 15_000;
	private int mReadTimeoutMillis = 60_000;
	private int mMaxAttempts = 3;
	private long mRetryPauseMillis = 1_000;

	public WebClient connectTimeout(int millis) {
		mConnectTimeoutMillis = millis;
		return this;
	}

	public WebClient readTimeout(int millis) {
		mReadTimeoutMillis = millis;
		return this;
	}

	/** Total attempts per request, at least 1. */
	public WebClient maxAttempts(int attempts) {
		mMaxAttempts = Math.max(1, attempts);
		return this;
	}

	public WebClient retryPause(long millis) {
		mRetryPauseMillis = Math.max(0, millis);
		return this;
	}

	/**
	 * GETs a URL. Retries network failures and 429/5xx answers; any other status
	 * (including 404) is returned to the caller.
	 *
	 * @param accept the Accept header, e.g. {@code application/json}; may be null
	 */
	public Response get(String url, String accept) throws IOException {
		return send("GET", url, accept, null, null);
	}

	/**
	 * POSTs a body, such as JSON, to a URL. Retries like {@link #get}; only use it for
	 * requests that are safe to repeat (look-ups, analyses), as every RONE plugin's are.
	 *
	 * @param contentType the body's type, e.g. {@code application/json}
	 */
	public Response post(String url, String contentType, String body, String accept) throws IOException {
		return send("POST", url, accept, contentType, body == null ? "" : body);
	}

	private Response send(String method, String url, String accept, String contentType, String body) throws IOException {
		IOException last = null;
		for (int attempt = 1; attempt <= mMaxAttempts; attempt++) {
			try {
				Response response = once(method, url, accept, contentType, body);
				if (!isRetryable(response.getStatus()) || attempt == mMaxAttempts) {
					return response;
				}
			} catch (javax.net.ssl.SSLHandshakeException e) {
				if (!isCertificateProblem(e)) {
					// A reset during the handshake is worth another try.
					last = e;
					if (attempt == mMaxAttempts) {
						break;
					}
					pause(attempt);
					continue;
				}
				// An untrusted certificate will not change on a retry.
				throw new javax.net.ssl.SSLHandshakeException("Could not make a secure connection to " + host(url)
						+ ": its certificate is not trusted by this Java (" + System.getProperty("java.version")
						+ ") or by the operating system. Updating Java usually fixes this. (" + e.getMessage() + ")");
			} catch (IOException e) {
				last = e;
				if (attempt == mMaxAttempts) {
					break;
				}
			}
			pause(attempt);
		}
		throw last != null ? last : new IOException("No response from " + url);
	}

	static boolean isCertificateProblem(Throwable e) {
		for (Throwable t = e; t != null; t = t.getCause()) {
			if (t instanceof java.security.cert.CertificateException
					|| (t.getMessage() != null && t.getMessage().contains("PKIX"))) {
				return true;
			}
		}
		return false;
	}

	private static String host(String url) {
		try {
			return new URL(url).getHost();
		} catch (java.net.MalformedURLException e) {
			return url;
		}
	}

	static boolean isRetryable(int status) {
		return status == 429 || status >= 500;
	}

	private void pause(int attempt) throws IOException {
		try {
			Thread.sleep(mRetryPauseMillis * attempt);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new IOException("Interrupted while waiting to retry", e);
		}
	}

	private Response once(String method, String url, String accept, String contentType, String body)
			throws IOException {
		HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
		if (connection instanceof javax.net.ssl.HttpsURLConnection) {
			((javax.net.ssl.HttpsURLConnection) connection).setSSLSocketFactory(SystemTrust.socketFactory());
		}
		try {
			connection.setRequestMethod(method);
			connection.setConnectTimeout(mConnectTimeoutMillis);
			connection.setReadTimeout(mReadTimeoutMillis);
			connection.setInstanceFollowRedirects(true);
			connection.setRequestProperty("User-Agent", USER_AGENT);
			if (accept != null) {
				connection.setRequestProperty("Accept", accept);
			}
			if (body != null) {
				byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
				connection.setDoOutput(true);
				connection.setRequestProperty("Content-Type", contentType == null ? "application/json" : contentType);
				connection.setFixedLengthStreamingMode(bytes.length);
				try (java.io.OutputStream out = connection.getOutputStream()) {
					out.write(bytes);
				}
			}
			int status = connection.getResponseCode();
			InputStream stream = status >= 400 ? connection.getErrorStream() : connection.getInputStream();
			String answer = stream == null ? "" : read(stream, charsetOf(connection.getContentType()));
			return new Response(url, status, answer);
		} finally {
			connection.disconnect();
		}
	}

	static Charset charsetOf(String contentType) {
		if (contentType != null) {
			for (String part : contentType.split(";")) {
				String p = part.trim();
				if (p.toLowerCase(java.util.Locale.ROOT).startsWith("charset=")) {
					try {
						return Charset.forName(p.substring(8).replace("\"", "").trim());
					} catch (RuntimeException e) {
						break;
					}
				}
			}
		}
		return StandardCharsets.UTF_8;
	}

	private static String read(InputStream stream, Charset charset) throws IOException {
		try (InputStream in = stream) {
			ByteArrayOutputStream out = new ByteArrayOutputStream();
			byte[] buffer = new byte[8192];
			int n;
			while ((n = in.read(buffer)) != -1) {
				out.write(buffer, 0, n);
			}
			return new String(out.toByteArray(), charset);
		}
	}

	/** URL-encodes one path segment or query value (spaces become %20, not +). */
	public static String encode(String value) {
		try {
			return URLEncoder.encode(value, "UTF-8").replace("+", "%20");
		} catch (UnsupportedEncodingException e) {
			throw new IllegalStateException(e);
		}
	}
}
