package com.epicstudios.epiclauncher;

/** The few drawing calls the mod needs, implemented once per Minecraft version. */
public interface Gfx {
	void fill(int x0, int y0, int x1, int y1, int argb);

	void gradient(int x0, int y0, int x1, int y1, int topArgb, int bottomArgb);

	void text(String s, int x, int y, int argb, boolean shadow);

	int textWidth(String s);

	/** Draws a whole texture from the epiclauncher namespace, scaled to w x h. */
	void image(String path, int x, int y, int w, int h);

	/** Draws one of the flat icons (textures/icons/<name>.png) in a colour. */
	void icon(String name, int x, int y, int size, int argb);

	/** Draws the newest picture of a running video export. */
	void preview(int x, int y, int w, int h);

	/** Draws the outside of a cape (client/mods/CapeArt.java); texture is from Game.texture. */
	void cape(Object texture, int x, int y, int w, int h);

	/** Moves the origin to (x, y) and scales everything drawn until pop(). */
	void push(float x, float y, float scale);

	void pop();

	/** Draws an item icon (16 x 16). */
	void item(Object stack, int x, int y);

	/** Durability bar and count over an item icon. */
	void itemBar(Object stack, int x, int y);

	/** Potion effect icon (18 x 18). */
	void effect(Object effect, int x, int y);

	/** Only draws inside this box (current scale applies) until endClip(). */
	void clip(int x0, int y0, int x1, int y1);

	void endClip();

	/** Puts what follows on top of everything drawn so far. */
	void layer();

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

	/** Filled box with slightly rounded corners. */
	default void round(int x0, int y0, int x1, int y1, int argb) {
		if (argb >>> 24 == 0) return;
		if (x1 - x0 < 6 || y1 - y0 < 6) {
			fill(x0, y0, x1, y1, argb);
			return;
		}
		fill(x0 + 2, y0, x1 - 2, y0 + 1, argb);
		fill(x0 + 1, y0 + 1, x1 - 1, y0 + 2, argb);
		fill(x0, y0 + 2, x1, y1 - 2, argb);
		fill(x0 + 1, y1 - 2, x1 - 1, y1 - 1, argb);
		fill(x0 + 2, y1 - 1, x1 - 2, y1, argb);
	}

	/** Outline that matches round(). */
	default void roundLine(int x0, int y0, int x1, int y1, int argb) {
		fill(x0 + 2, y0, x1 - 2, y0 + 1, argb);
		fill(x0 + 2, y1 - 1, x1 - 2, y1, argb);
		fill(x0, y0 + 2, x0 + 1, y1 - 2, argb);
		fill(x1 - 1, y0 + 2, x1, y1 - 2, argb);
		fill(x0 + 1, y0 + 1, x0 + 2, y0 + 2, argb);
		fill(x1 - 2, y0 + 1, x1 - 1, y0 + 2, argb);
		fill(x0 + 1, y1 - 2, x0 + 2, y1 - 1, argb);
		fill(x1 - 2, y1 - 2, x1 - 1, y1 - 1, argb);
	}

	/** Shortens text with "..." so it fits in maxW. */
	default String fit(String s, int maxW) {
		if (textWidth(s) <= maxW) return s;
		int n = s.length();
		while (n > 1 && textWidth(s.substring(0, n) + "...") > maxW) n--;
		return s.substring(0, n) + "...";
	}

	default void panel(int x0, int y0, int x1, int y1) {
		fill(x0 + 1, y0, x1 - 1, y1, Theme.alpha(Theme.PANEL, 0xEE));
		fill(x0, y0 + 1, x0 + 1, y1 - 1, Theme.LINE);
		fill(x1 - 1, y0 + 1, x1, y1 - 1, Theme.LINE);
		fill(x0 + 1, y0, x1 - 1, y0 + 1, Theme.LINE);
		fill(x0 + 1, y1 - 1, x1 - 1, y1, Theme.LINE);
	}
}
