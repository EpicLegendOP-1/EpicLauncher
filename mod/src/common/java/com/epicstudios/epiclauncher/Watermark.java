package com.epicstudios.epiclauncher;

/** "Epic Launcher" badge with the cube logo, drawn in the bottom-left corner. */
public final class Watermark {
	private Watermark() {}

	public static final String NAME_A = "Epic";
	public static final String NAME_B = " Launcher";

	/** Draws the badge with its bottom edge at bottomY. Returns the badge height. */
	public static int draw(Gfx g, int x, int bottomY, float alpha) {
		int a = Math.max(0, Math.min(255, Math.round(alpha * 255)));
		if (a < 8) return 0;
		int textW = g.textWidth(NAME_A + NAME_B);
		int h = 16, w = 4 + 12 + 4 + textW + 6;
		int y = bottomY - h;
		g.fill(x, y, x + w, y + h, Theme.alpha(Theme.BG, a * 150 / 255));
		g.fill(x, y, x + 1, y + h, Theme.alpha(Theme.PURPLE, a));
		g.fill(x + 1, y + h - 1, x + w, y + h, Theme.alpha(Theme.PINK, a * 120 / 255));
		g.image("textures/logo.png", x + 4, y + 2, 12, 12);
		int tx = x + 4 + 12 + 4, ty = y + 4;
		g.text(NAME_A, tx, ty, Theme.alpha(Theme.PURPLE_LIGHT, Math.max(a, 5)), true);
		g.text(NAME_B, tx + g.textWidth(NAME_A), ty, Theme.alpha(0xFFFFFF, Math.max(a, 5)), true);
		return h;
	}
}
