package com.epicstudios.epiclauncher.lite;

/** The "Epic Launcher" watermark with the cube logo, drawn in the bottom-left corner. */
public final class Badge {
	private Badge() {}

	public static int draw(Draw g, int x, int bottomY, float alpha) {
		int a = Math.max(0, Math.min(255, Math.round(alpha * 255)));
		if (a < 8) return 0;
		String na = "Epic", nb = " Launcher";
		int textW = g.textWidth(na + nb);
		int h = 16, w = 4 + 12 + 4 + textW + 6;
		int y = bottomY - h;
		g.fill(x, y, x + w, y + h, Colors.alpha(Colors.BG, a * 150 / 255));
		g.fill(x, y, x + 1, y + h, Colors.alpha(Colors.PURPLE, a));
		g.fill(x + 1, y + h - 1, x + w, y + h, Colors.alpha(Colors.PINK, a * 120 / 255));
		g.logo(x + 4, y + 2, 12, 12);
		int tx = x + 20, ty = y + 4;
		g.text(na, tx, ty, Colors.alpha(Colors.PURPLE_LIGHT, Math.max(a, 5)), true);
		g.text(nb, tx + g.textWidth(na), ty, Colors.alpha(0xFFFFFF, Math.max(a, 5)), true);
		return h;
	}

	/** Title screen extras: accent bar on top and a smaller badge bottom-left. */
	public static void title(Draw g) {
		g.accentBar(0, 0, g.width(), 2);
		g.push(2, g.height() - 12, 0.75f);
		draw(g, 0, 0, 1f);
		g.pop();
	}

	/** In-game HUD badge. */
	public static void hud(Draw g) {
		draw(g, 3, g.height() - 3, 0.85f);
	}
}
