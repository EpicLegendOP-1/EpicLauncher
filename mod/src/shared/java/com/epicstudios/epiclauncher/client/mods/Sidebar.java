package com.epicstudios.epiclauncher.client.mods;

import com.epicstudios.epiclauncher.client.Modules;

/** The Scoreboard mod while Minecraft draws the scoreboard: every version asks this what to draw. */
public final class Sidebar {
	/** Draws a rectangle. */
	public interface Fill {
		void fill(int x0, int y0, int x1, int y1, int color);
	}

	private static final int NONE = Integer.MAX_VALUE;
	private static int x0, y0, x1, y1;
	/** How wide it was the last time, because its place has to be known before it is drawn. */
	private static int wide = 80;

	private Sidebar() {}

	private static VisualMods.ScoreboardMod m() { return Modules.SCOREBOARD; }

	public static boolean on() { return m().enabled(); }

	public static boolean hidden() { return on() && m().hide.on(); }

	public static float scale() { return m().size.f(); }

	/** Where the scoreboard goes on a screen this wide. It grows from the middle of the right edge. */
	public static float x(int screen) {
		float s = scale(), room = Math.max(0, screen - (wide + 2) * s);
		return screen * (1 - s) - room * m().left.f() / 100;
	}

	public static float y(int screen) { return screen * (1 - scale()) / 2 + m().offset.f(); }

	public static void begin() {
		x0 = y0 = NONE;
		x1 = y1 = -NONE;
	}

	/** One of the scoreboard's own rectangles. */
	public static void fill(boolean title, int ax, int ay, int bx, int by, int color, Fill to) {
		if (!on()) {
			to.fill(ax, ay, bx, by, color);
			return;
		}
		if (title && !m().title.on()) return;
		x0 = Math.min(x0, Math.min(ax, bx));
		y0 = Math.min(y0, Math.min(ay, by));
		x1 = Math.max(x1, Math.max(ax, bx));
		y1 = Math.max(y1, Math.max(ay, by));
		if (m().background.on()) to.fill(ax, ay, bx, by, title ? m().head.get() : m().fill.get());
	}

	public static boolean title() { return !on() || m().title.on(); }

	public static boolean numbers() { return !on() || m().numbers.on(); }

	/** The colour of text that has none of its own. */
	public static int text(int color) { return on() && !m().text.get().equals(m().text.def) ? m().text.get() | 0xFF000000 : color; }

	public static boolean shadow() { return on() && m().shadow.on(); }

	/** After everything else was drawn. */
	public static void end(Fill to) {
		if (!on() || x0 == NONE) return;
		wide = x1 - x0;
		if (!m().border.on()) return;
		int w = m().width.i(), c = m().line.get();
		to.fill(x0 - w, y0 - w, x1 + w, y0, c);
		to.fill(x0 - w, y1, x1 + w, y1 + w, c);
		to.fill(x0 - w, y0, x0, y1, c);
		to.fill(x1, y0, x1 + w, y1, c);
	}
}
