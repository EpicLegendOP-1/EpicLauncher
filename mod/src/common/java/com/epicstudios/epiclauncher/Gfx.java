package com.epicstudios.epiclauncher;

/** The few drawing calls the mod needs, implemented once per Minecraft version. */
public interface Gfx {
	void fill(int x0, int y0, int x1, int y1, int argb);

	void gradient(int x0, int y0, int x1, int y1, int topArgb, int bottomArgb);

	void text(String s, int x, int y, int argb, boolean shadow);

	int textWidth(String s);

	/** Draws a whole texture from the epiclauncher namespace, scaled to w x h. */
	void image(String path, int x, int y, int w, int h);

	/** Moves the origin to (x, y) and scales everything drawn until pop(). */
	void push(float x, float y, float scale);

	void pop();

	int width();

	int height();

	default void centeredText(String s, int cx, int y, int argb) {
		text(s, cx - textWidth(s) / 2, y, argb, true);
	}

	/** Horizontal purple -> pink -> orange accent bar, drawn in slices. */
	default void accentBar(int x0, int y0, int x1, int y1) {
		int w = Math.max(1, x1 - x0);
		int steps = Math.min(w, 48);
		for (int i = 0; i < steps; i++) {
			int a = x0 + w * i / steps, b = x0 + w * (i + 1) / steps;
			float t = i / (float) Math.max(1, steps - 1);
			int c = t < 0.5f ? Theme.mix(Theme.PURPLE, Theme.PINK, t * 2) : Theme.mix(Theme.PINK, Theme.ORANGE, (t - 0.5f) * 2);
			fill(a, y0, b, y1, c);
		}
	}

	default void panel(int x0, int y0, int x1, int y1) {
		fill(x0 + 1, y0, x1 - 1, y1, Theme.alpha(Theme.PANEL, 0xEE));
		fill(x0, y0 + 1, x0 + 1, y1 - 1, Theme.LINE);
		fill(x1 - 1, y0 + 1, x1, y1 - 1, Theme.LINE);
		fill(x0 + 1, y0, x1 - 1, y0 + 1, Theme.LINE);
		fill(x0 + 1, y1 - 1, x1 - 1, y1, Theme.LINE);
	}
}
