package com.epicstudios.epiclauncher.lite;

/** Drawing calls for older Minecraft versions, implemented once per version. */
public interface Draw {
	void fill(int x0, int y0, int x1, int y1, int argb);

	void text(String s, int x, int y, int argb, boolean shadow);

	int textWidth(String s);

	/** Draws the Epic Launcher cube logo scaled to w x h. */
	void logo(int x, int y, int w, int h);

	void push(float x, float y, float scale);

	void pop();

	int width();

	int height();

	default void centeredText(String s, int cx, int y, int argb) {
		text(s, cx - textWidth(s) / 2, y, argb, true);
	}

	default void gradient(int x0, int y0, int x1, int y1, int top, int bottom) {
		int h = Math.max(1, y1 - y0);
		int steps = Math.min(h, 32);
		for (int i = 0; i < steps; i++) {
			int a = y0 + h * i / steps, b = y0 + h * (i + 1) / steps;
			fill(x0, a, x1, b, Colors.mix(top, bottom, i / (float) Math.max(1, steps - 1)));
		}
	}

	default void accentBar(int x0, int y0, int x1, int y1) {
		int w = Math.max(1, x1 - x0);
		int steps = Math.min(w, 48);
		for (int i = 0; i < steps; i++) {
			int a = x0 + w * i / steps, b = x0 + w * (i + 1) / steps;
			float t = i / (float) Math.max(1, steps - 1);
			int c = t < 0.5f ? Colors.mix(Colors.PURPLE, Colors.PINK, t * 2) : Colors.mix(Colors.PINK, Colors.ORANGE, (t - 0.5f) * 2);
			fill(a, y0, b, y1, c);
		}
	}

	default void panel(int x0, int y0, int x1, int y1) {
		fill(x0 + 1, y0, x1 - 1, y1, Colors.alpha(Colors.PANEL, 0xEE));
		fill(x0, y0 + 1, x0 + 1, y1 - 1, Colors.LINE);
		fill(x1 - 1, y0 + 1, x1, y1 - 1, Colors.LINE);
		fill(x0 + 1, y0, x1 - 1, y0 + 1, Colors.LINE);
		fill(x0 + 1, y1 - 1, x1 - 1, y1, Colors.LINE);
	}

	/** A flat launcher-style button. */
	default void button(int x, int y, int w, int h, String label, boolean hover, boolean active) {
		int bg = !active ? 0xFF1A1C21 : hover ? 0xFF2A2440 : Colors.PANEL2;
		fill(x, y, x + w, y + h, bg);
		int edge = !active ? Colors.LINE : hover ? Colors.PURPLE : 0xFF3A3F4B;
		fill(x, y, x + w, y + 1, edge);
		fill(x, y + h - 1, x + w, y + h, hover && active ? Colors.PINK : edge);
		fill(x, y, x + 1, y + h, edge);
		fill(x + w - 1, y, x + w, y + h, edge);
		String s = label;
		while (textWidth(s) > w - 8 && s.length() > 1) s = s.substring(0, s.length() - 1);
		centeredText(s, x + w / 2, y + (h - 8) / 2, !active ? Colors.MUTED : hover ? 0xFFFFFFFF : Colors.TEXT);
	}
}
