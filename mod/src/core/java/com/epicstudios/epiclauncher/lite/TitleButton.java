package com.epicstudios.epiclauncher.lite;

/** The small account pill at the top left of the title and multiplayer screens. */
public final class TitleButton {
	private TitleButton() {}

	public static int width(Draw g, String name) {
		return Math.min(150, g.textWidth("\u263A " + name) + 16);
	}

	public static void paint(Draw g, String name, int mx, int my) {
		int w = width(g, name);
		g.button(6, 6, w, 20, "\u263A " + name, hit(g, name, mx, my), true);
	}

	public static boolean hit(Draw g, String name, int mx, int my) {
		return mx >= 6 && my >= 6 && mx < 6 + width(g, name) && my < 26;
	}
}
