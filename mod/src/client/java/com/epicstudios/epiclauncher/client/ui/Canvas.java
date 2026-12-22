package com.epicstudios.epiclauncher.client.ui;

import com.epicstudios.epiclauncher.Gfx;
import com.epicstudios.epiclauncher.Theme;
import com.epicstudios.epiclauncher.client.Style;
import com.epicstudios.epiclauncher.platform.EpicScreen;
import com.epicstudios.epiclauncher.platform.Platform;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/**
 * Base for the client's own screens. They are drawn on a fixed-size canvas that is scaled by a
 * whole number of screen pixels, so text stays sharp and everything fits at any GUI scale.
 */
public abstract class Canvas extends EpicScreen {
	protected static final Minecraft mc = Minecraft.getInstance();
	protected int cw, ch;
	/** Canvas position and size on the screen, in GUI pixels. */
	protected float ox, oy, s = 1;
	/** Mouse position on the canvas. */
	protected double mx, my;
	private final long opened = System.nanoTime();
	private long lastFrame = System.nanoTime();
	/** Seconds since the last frame. */
	protected float dt;
	protected String tooltip;

	protected Canvas(String title, int cw, int ch) {
		super(Component.literal(title));
		this.cw = cw;
		this.ch = ch;
	}

	@Override
	protected void init() {
		var win = mc.getWindow();
		float gui = win.getWidth() / (float) Math.max(1, width);
		int k = (int) Math.max(1, Math.min((win.getWidth() - 16f) / cw, (win.getHeight() - 16f) / ch));
		s = k / gui;
		// on tiny windows even one pixel per unit is too big, so shrink to fit
		s = Math.min(s, Math.min(width / (float) cw, height / (float) ch));
		ox = Math.round((width - cw * s) / 2 * gui) / gui;
		oy = Math.round((height - ch * s) / 2 * gui) / gui;
	}

	@Override
	protected boolean ownBackground() {
		return true;
	}

	/** 0 to 1 while the screen opens. */
	protected float appear() {
		if (!Style.ANIMATIONS.on()) return 1;
		float t = Math.min(1, (System.nanoTime() - opened) / 180_000_000f);
		return 1 - (1 - t) * (1 - t) * (1 - t);
	}

	@Override
	protected void paintBackground(Gfx g) {
		g.fill(0, 0, width, height, Theme.alpha(0x07070B, Math.round((mc.level == null ? 235 : 120) * appear())));
	}

	@Override
	protected void paintForeground(Gfx g) {
		long now = System.nanoTime();
		dt = Math.min(0.1f, (now - lastFrame) / 1e9f);
		lastFrame = now;
		mx = (mouseX - ox) / s;
		my = (mouseY - oy) / s;
		tooltip = null;
		float a = appear();
		g.push(ox, oy + (1 - a) * 14, s);
		paint(g);
		if (tooltip != null) {
			g.layer();
			int tw = g.textWidth(tooltip), tx = (int) Math.min(cw - tw - 10, mx + 8), ty = (int) my + 12;
			if (ty > ch - 18) ty = (int) my - 18;
			g.round(tx, ty, tx + tw + 8, ty + 15, 0xF20B0C10);
			g.text(tooltip, tx + 4, ty + 4, Theme.TEXT, false);
		}
		g.pop();
	}

	protected abstract void paint(Gfx g);

	protected boolean over(double x0, double y0, double x1, double y1) {
		return mx >= x0 && my >= y0 && mx < x1 && my < y1;
	}

	protected static void click() {
		if (Style.SOUNDS.on()) Platform.clickSound();
	}

	/** Draws a button and returns true while the mouse is over it. */
	protected boolean button(Gfx g, String label, int x, int y, int w, int h, boolean primary) {
		boolean hover = over(x, y, x + w, y + h);
		int c = primary ? Style.accent() : Style.card() | 0xFF000000;
		g.round(x, y, x + w, y + h, hover ? Theme.mix(c, 0xFFFFFFFF, 0.14f) : c);
		if (!primary) g.roundLine(x, y, x + w, y + h, hover ? Style.accent() : Theme.LINE);
		String t = g.fit(label, w - 6);
		g.text(t, x + (w - g.textWidth(t)) / 2, y + (h - 8) / 2 + 1, 0xFFFFFFFF, false);
		return hover;
	}

	protected void toggle(Gfx g, int x, int y, float on) {
		g.round(x, y, x + 20, y + 11, Theme.mix(0xFF3A404C, Style.accent(), on));
		int k = Math.round(x + 2 + 9 * on);
		g.fill(k, y + 2, k + 7, y + 9, 0xFFFFFFFF);
	}

	protected void logo(Gfx g, int x, int y) {
		g.image("textures/logo.png", x, y, 18, 18);
		g.text("EPIC", x + 23, y + 1, 0xFFFFFFFF, true);
		g.text("CLIENT", x + 23, y + 10, Style.accent(), true);
	}

	protected double canvasX(double x) {
		return (x - ox) / s;
	}

	protected double canvasY(double y) {
		return (y - oy) / s;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
