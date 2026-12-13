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

import java.security.KeyStore;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.List;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManager;
import javax.net.ssl.TrustManagerFactory;
import javax.net.ssl.X509TrustManager;

/**
 * HTTPS trust for RONE's web requests: Java's own certificate authorities, and also the
 * operating system's, where Java can read them (Windows and macOS).
 *
 * <p>Garuda 1.4 runs gadgets on the Java 8 it finds on the PATH, often an old update whose
 * list of certificate authorities is years out of date. On 2026-12-13, Java 8u172 rejected
 * g:Profiler's certificate (issued under the HARICA TLS ECC Root CA 2021) although Windows
 * trusted it. Asking the operating system as well fixes that without weakening any check: a
 * certificate is accepted only if Java or the operating system trusts it, exactly as a browser
 * on that computer would.
 */
public final class SystemTrust {

	private static volatile SSLSocketFactory sFactory;

	private SystemTrust() {
	}

	/** A socket factory that trusts Java's and the operating system's authorities. */
	public static SSLSocketFactory socketFactory() {
		SSLSocketFactory f = sFactory;
		if (f == null) {
			synchronized (SystemTrust.class) {
				f = sFactory;
				if (f == null) {
					f = build();
					sFactory = f;
				}
			}
		}
		return f;
	}

	private static SSLSocketFactory build() {
		List<X509TrustManager> managers = new ArrayList<>();
		add(managers, null);
		String os = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT);
		if (os.contains("windows")) {
			add(managers, "Windows-ROOT");
		} else if (os.contains("mac")) {
			add(managers, "KeychainStore");
		}
		try {
			SSLContext context = SSLContext.getInstance("TLS");
			context.init(null, new TrustManager[] { new AnyOf(managers) }, null);
			return context.getSocketFactory();
		} catch (Exception e) {
			return (SSLSocketFactory) SSLSocketFactory.getDefault();
		}
	}

	/** Adds the trust manager for a key store type, or Java's default when {@code type} is null. */
	static void add(List<X509TrustManager> managers, String type) {
		try {
			KeyStore store = null;
			if (type != null) {
				store = KeyStore.getInstance(type);
				store.load(null, null);
			}
			TrustManagerFactory factory = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
			factory.init(store);
			for (TrustManager m : factory.getTrustManagers()) {
				if (m instanceof X509TrustManager) {
					managers.add((X509TrustManager) m);
				}
			}
		} catch (Exception e) {
			// That store is not available on this system; the others still apply.
		}
	}

	/** Trusts a server if any of its managers does. */
	static final class AnyOf implements X509TrustManager {
		private final List<X509TrustManager> mManagers;

		AnyOf(List<X509TrustManager> managers) {
			mManagers = managers;
		}

		@Override
		public void checkServerTrusted(X509Certificate[] chain, String authType) throws CertificateException {
			CertificateException first = null;
			for (X509TrustManager m : mManagers) {
				try {
					m.checkServerTrusted(chain, authType);
					return;
				} catch (CertificateException e) {
					if (first == null) {
						first = e;
					}
				}
			}
			throw first != null ? first : new CertificateException("No trust store available");
		}

		@Override
		public void checkClientTrusted(X509Certificate[] chain, String authType) throws CertificateException {
			CertificateException first = null;
			for (X509TrustManager m : mManagers) {
				try {
					m.checkClientTrusted(chain, authType);
					return;
				} catch (CertificateException e) {
					if (first == null) {
						first = e;
					}
				}
			}
			throw first != null ? first : new CertificateException("No trust store available");
		}

		@Override
		public X509Certificate[] getAcceptedIssuers() {
			List<X509Certificate> all = new ArrayList<>();
			for (X509TrustManager m : mManagers) {
				for (X509Certificate c : m.getAcceptedIssuers()) {
					all.add(c);
				}
			}
			return all.toArray(new X509Certificate[0]);
		}
	}
}
