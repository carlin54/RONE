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
package rone.ui;

import java.awt.Image;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

import javax.swing.ImageIcon;

/** Loads RONE's icons from the jar ({@code /rone/icons}). */
public final class Icons {

	/** The RONE logo at the size dialogs show it. */
	public static final String APP_ICON = "rone_icon_64.png";

	/** The logo's sizes. Title bars, the taskbar and Alt+Tab each use a different one. */
	static final int[] APP_ICON_SIZES = { 16, 32, 48, 64, 128, 256 };

	private Icons() {
	}

	/** The icon, or {@code null} if it is missing from the jar. */
	public static ImageIcon load(String name) {
		URL url = Icons.class.getResource("/rone/icons/" + name);
		return url == null ? null : new ImageIcon(url);
	}

	/** The RONE window icon in every size, for {@link java.awt.Window#setIconImages}. */
	public static List<Image> appImages() {
		List<Image> images = new ArrayList<>();
		for (int size : APP_ICON_SIZES) {
			ImageIcon icon = load("rone_icon_" + size + ".png");
			if (icon != null) {
				images.add(icon.getImage());
			}
		}
		return images;
	}
}
