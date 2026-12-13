package rone.plugins;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import javax.net.ssl.SSLHandshakeException;
import javax.net.ssl.X509TrustManager;

import org.junit.jupiter.api.Test;

class SystemTrustTest {

	static X509TrustManager manager(boolean trusts, List<String> calls, String name) {
		return new X509TrustManager() {
			@Override
			public void checkServerTrusted(X509Certificate[] chain, String authType) throws CertificateException {
				calls.add(name);
				if (!trusts) {
					throw new CertificateException(name + " says no");
				}
			}

			@Override
			public void checkClientTrusted(X509Certificate[] chain, String authType) throws CertificateException {
				checkServerTrusted(chain, authType);
			}

			@Override
			public X509Certificate[] getAcceptedIssuers() {
				return new X509Certificate[0];
			}
		};
	}

	@Test
	void trustedIfJavaOrTheSystemTrustsIt() throws CertificateException {
		List<String> calls = new ArrayList<>();
		new SystemTrust.AnyOf(Arrays.asList(manager(false, calls, "java"), manager(true, calls, "windows")))
				.checkServerTrusted(new X509Certificate[0], "ECDHE_ECDSA");
		assertThat(calls).containsExactly("java", "windows");
	}

	@Test
	void rejectedIfNoneTrustsIt() {
		List<String> calls = new ArrayList<>();
		assertThatThrownBy(() -> new SystemTrust.AnyOf(Arrays.asList(manager(false, calls, "java"),
				manager(false, calls, "windows"))).checkServerTrusted(new X509Certificate[0], "RSA"))
				.isInstanceOf(CertificateException.class).hasMessage("java says no");
		assertThatThrownBy(() -> new SystemTrust.AnyOf(new ArrayList<>()).checkServerTrusted(new X509Certificate[0], "RSA"))
				.isInstanceOf(CertificateException.class);
	}

	@Test
	void javasOwnAuthoritiesAreAlwaysIncluded() {
		List<X509TrustManager> managers = new ArrayList<>();
		SystemTrust.add(managers, null);
		assertThat(managers).isNotEmpty();
		assertThat(managers.get(0).getAcceptedIssuers()).isNotEmpty();
		SystemTrust.add(managers, "NoSuchStoreType");
		assertThat(managers).hasSize(1);
		assertThat(SystemTrust.socketFactory()).isSameAs(SystemTrust.socketFactory());
	}

	@Test
	void certificateProblemsAreTold() {
		assertThat(WebClient.isCertificateProblem(new SSLHandshakeException(
				"sun.security.validator.ValidatorException: PKIX path building failed"))).isTrue();
		SSLHandshakeException wrapped = new SSLHandshakeException("handshake");
		wrapped.initCause(new CertificateException("expired"));
		assertThat(WebClient.isCertificateProblem(wrapped)).isTrue();
		assertThat(WebClient.isCertificateProblem(new SSLHandshakeException("Remote host terminated the handshake")))
				.isFalse();
	}
}
