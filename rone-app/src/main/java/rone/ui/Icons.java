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

import java.net.URL;

import javax.swing.ImageIcon;

/** Loads RONE's icons from the jar ({@code /rone/icons}). */
public final class Icons {

	public static final String APP_ICON = "rone_icon.png";

	private Icons() {
	}

	/** The icon, or {@code null} if it is missing from the jar. */
	public static ImageIcon load(String name) {
		URL url = Icons.class.getResource("/rone/icons/" + name);
		return url == null ? null : new ImageIcon(url);
	}

	/** The RONE window icon, or {@code null}. */
	public static java.awt.Image appImage() {
		ImageIcon icon = load(APP_ICON);
		return icon == null ? null : icon.getImage();
	}
}
