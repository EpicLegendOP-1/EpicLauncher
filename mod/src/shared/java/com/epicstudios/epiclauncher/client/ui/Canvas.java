package com.epicstudios.epiclauncher.client.ui;

import com.epicstudios.epiclauncher.Gfx;
import com.epicstudios.epiclauncher.Theme;
import com.epicstudios.epiclauncher.client.Game;
import com.epicstudios.epiclauncher.client.Page;
import com.epicstudios.epiclauncher.client.Style;
import java.util.ArrayList;
import java.util.List;

/**
 * Base for the client's own screens. They are drawn on a fixed-size canvas that is scaled by a
 * whole number of screen pixels, so text stays sharp and everything fits at any GUI scale.
 */
public abstract class Canvas extends Page {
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
		super(title);
		this.cw = cw;
		this.ch = ch;
	}

	@Override
	public void init() {
		float gui = windowW / (float) Math.max(1, width);
		int k = (int) Math.max(1, Math.min((windowW - 16f) / cw, (windowH - 16f) / ch));
		s = k / gui;
		// on tiny windows even one pixel per unit is too big, so shrink to fit
		s = Math.min(s, Math.min(width / (float) cw, height / (float) ch));
		ox = Math.round((width - cw * s) / 2 * gui) / gui;
		oy = Math.round((height - ch * s) / 2 * gui) / gui;
	}

	// ---- things to click ----

	protected interface Click {
		void run(int button);
	}

	private static final class Hit {
		final int x0, y0, x1, y1;
		final Click run;

		Hit(int x0, int y0, int x1, int y1, Click run) {
			this.x0 = x0;
			this.y0 = y0;
			this.x1 = x1;
			this.y1 = y1;
			this.run = run;
		}
	}

	private final List<Hit> hits = new ArrayList<Hit>();

	/** Forgets every click area. The ones added last win when they overlap. */
	protected void clearHits() {
		hits.clear();
	}

	protected void hit(int x0, int y0, int x1, int y1, Click run) {
		hits.add(new Hit(x0, y0, x1, y1, run));
	}

	/** Runs what is under a click. */
	protected boolean clickAt(double x, double y, int button) {
		for (int i = hits.size() - 1; i >= 0; i--) {
			Hit h = hits.get(i);
			if (x < h.x0 || y < h.y0 || x >= h.x1 || y >= h.y1) continue;
			click();
			h.run.run(button);
			return true;
		}
		return false;
	}

	/** 0 to 1 while the screen opens. */
	protected float appear() {
		if (!Style.ANIMATIONS.on()) return 1;
		float t = Math.min(1, (System.nanoTime() - opened) / 180_000_000f);
		return 1 - (1 - t) * (1 - t) * (1 - t);
	}

	@Override
	public void paintBackground(Gfx g) {
		g.fill(0, 0, width, height, Theme.alpha(0x07070B, Math.round((Game.I.inWorld() ? 120 : 235) * appear())));
	}

	@Override
	public void paintForeground(Gfx g) {
		Style.frame();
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
		if (Style.SOUNDS.on()) Game.I.sound("click");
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

	/** A button with a picture instead of words. */
	protected boolean iconButton(Gfx g, String icon, int x, int y, int w, int h, int argb) {
		boolean hover = over(x, y, x + w, y + h);
		if (hover) g.round(x, y, x + w, y + h, 0x28FFFFFF);
		int size = Math.min(w, h) - 5;
		g.icon(icon, x + (w - size) / 2, y + (h - size) / 2, size, hover ? 0xFFFFFFFF : argb);
		return hover;
	}

	// ---- a scrolling list with a bar that can be dragged ----

	protected float scroll, scrollTo;
	/** Height of everything in the list, and the part of the canvas it shows in. */
	protected int contentH, viewTop, viewBottom, barX;
	private boolean barDragging;
	private double barGrab;

	protected void scrollArea(int top, int bottom, int barX) {
		viewTop = top;
		viewBottom = bottom;
		this.barX = barX;
		int view = bottom - top;
		if (barDragging) {
			int bar = barHeight(view);
			scroll = scrollTo = (float) ((my - barGrab - top) / Math.max(1, view - bar) * (contentH - view));
		}
		scrollTo = Math.max(0, Math.min(scrollTo, contentH - view));
		scroll = Math.max(0, Math.min(scroll, contentH - view));
		scroll += (scrollTo - scroll) * (Style.ANIMATIONS.on() ? Math.min(1, dt * 18) : 1);
	}

	protected boolean inView() {
		return my >= viewTop && my < viewBottom;
	}

	/** Like hit(), but only for the part that is not scrolled away. */
	protected void hitIn(int x0, int y0, int x1, int y1, Click run) {
		y0 = Math.max(y0, viewTop);
		y1 = Math.min(y1, viewBottom);
		if (y0 < y1) hit(x0, y0, x1, y1, run);
	}

	protected void jumpTop() {
		scroll = scrollTo = 0;
	}

	private int barHeight(int view) {
		return Math.max(24, view * view / Math.max(1, contentH));
	}

	protected void scrollBar(Gfx g) {
		final int view = viewBottom - viewTop;
		if (contentH <= view) {
			barDragging = false;
			return;
		}
		final int bar = barHeight(view), y = viewTop + Math.round((view - bar) * scroll / (contentH - view));
		boolean hover = barDragging || over(barX - 2, viewTop, barX + 9, viewBottom);
		g.round(barX, viewTop, barX + 7, viewBottom, 0x28FFFFFF);
		g.round(barX, y, barX + 7, y + bar, barDragging ? Style.accent() : hover ? 0xFFD5D8DE : 0xFF8A909C);
		hit(barX - 2, viewTop, barX + 9, viewBottom, b -> {
			barDragging = true;
			// a click beside the handle brings the handle to the mouse
			barGrab = my >= y && my < y + bar ? my - y : bar / 2.0;
		});
	}

	@Override
	public boolean onRelease(double x, double y, int button) {
		barDragging = false;
		return false;
	}

	@Override
	public boolean onScroll(double x, double y, double amount) {
		scrollTo = (float) Math.max(0, Math.min(contentH - (viewBottom - viewTop), scrollTo - amount * 36));
		return true;
	}
}
