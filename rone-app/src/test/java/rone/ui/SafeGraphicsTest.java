package rone.ui;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class SafeGraphicsTest {

	private final String original = System.getProperty("sun.java2d.d3d");

	@AfterEach
	void restore() {
		if (original == null) {
			System.clearProperty("sun.java2d.d3d");
		} else {
			System.setProperty("sun.java2d.d3d", original);
		}
	}

	@Test
	void turnsOffDirect3DByDefault() {
		System.clearProperty("sun.java2d.d3d");
		MainWindow.useSafeGraphics();
		assertThat(System.getProperty("sun.java2d.d3d")).isEqualTo("false");
	}

	@Test
	void keepsTheUsersChoice() {
		System.setProperty("sun.java2d.d3d", "true");
		MainWindow.useSafeGraphics();
		assertThat(System.getProperty("sun.java2d.d3d")).isEqualTo("true");
	}
}
