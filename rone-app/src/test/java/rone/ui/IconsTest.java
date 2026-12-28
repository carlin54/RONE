package rone.ui;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.nio.file.Paths;

import javax.imageio.ImageIO;
import javax.swing.ImageIcon;

import org.junit.jupiter.api.Test;

class IconsTest {

	private static final Path GADGET = Paths.get("..", "rone-gadget", "src", "gadget");

	@Test
	void everyLogoSizeIsInTheJarAtItsOwnSize() {
		for (int size : Icons.APP_ICON_SIZES) {
			ImageIcon icon = Icons.load("rone_icon_" + size + ".png");
			assertThat(icon).as("size %d", size).isNotNull();
			assertThat(icon.getIconWidth()).isEqualTo(size);
			assertThat(icon.getIconHeight()).isEqualTo(size);
		}
		assertThat(Icons.appImages()).hasSize(Icons.APP_ICON_SIZES.length);
		assertThat(Icons.load(Icons.APP_ICON)).isNotNull();
	}

	/** A small or see-through-edged image leaves part of the tile on Garuda's Dashboard empty. */
	@Test
	void garudaTileImageIsFullSizeAndHasNoTransparentPixels() throws Exception {
		BufferedImage tile = ImageIO.read(GADGET.resolve("icons/roneicon.png").toFile());
		assertThat(tile.getWidth()).isEqualTo(64);
		assertThat(tile.getHeight()).isEqualTo(64);
		for (int y = 0; y < tile.getHeight(); y++) {
			for (int x = 0; x < tile.getWidth(); x++) {
				assertThat(tile.getRGB(x, y) >>> 24).as("alpha at %d,%d", x, y).isEqualTo(255);
			}
		}
	}
}
