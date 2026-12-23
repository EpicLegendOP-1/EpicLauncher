package com.epicstudios.epiclauncher.client;

import com.epicstudios.epiclauncher.Gfx;

/**
 * A mod that draws a movable box on the HUD. The box remembers which side of the screen it
 * belongs to, so it stays in place when the window or GUI scale changes.
 */
public abstract class HudModule extends Module {
	/** 0 = left/top, 1 = centre, 2 = right/bottom. */
	public int anchorX, anchorY;
	public float dx, dy;
	private final int defAnchorX, defAnchorY;
	private final float defDx, defDy;
	/** Size in unscaled HUD pixels, updated by draw(). */
	public int w = 40, h = 14;

	public final Setting.Num scale = num("scale", "Size", 1, 0.5, 3, 0.01, "x");
	public final Setting.Bool background;
	public final Setting.Bool shadow = bool("shadow", "Text shadow", true);
	public final Setting.Color text;

	protected HudModule(String id, String name, String description, String icon, boolean on, int ax, int ay, float dx, float dy) {
		this(id, name, description, Category.HUD, icon, on, ax, ay, dx, dy);
	}

	protected HudModule(String id, String name, String description, Category category, String icon, boolean on, int ax, int ay, float dx, float dy) {
		super(id, name, description, category, icon, on);
		this.anchorX = defAnchorX = ax;
		this.anchorY = defAnchorY = ay;
		this.dx = defDx = dx;
		this.dy = defDy = dy;
		this.background = bool("background", "Background", true);
		this.text = color("text", "Text color", 0xFFFFFFFF);
	}

	/** Set when the player turns the box on: it then looks for a free spot near its usual place. */
	private boolean settle;

	@Override
	public void onEnable() {
		settle = anchorX == defAnchorX && anchorY == defAnchorY && dx == defDx && dy == defDy;
	}

	/** Moves away from boxes that are already on, up or down and towards the middle. */
	private void settle(int sw, int sh) {
		settle = false;
		if (!overlaps(sw, sh)) return;
		int dir = anchorY == 2 ? -1 : 1;
		float x0 = x(sw), y0 = y(sh), bw = w * scale.f(), bh = h * scale.f();
		for (int col = 0; col < 3; col++) {
			float px = x0 + (anchorX == 2 ? -1 : 1) * col * (bw + 4);
			for (float py = col == 0 ? y0 : dir > 0 ? 4 : sh - bh - 4; py >= 4 && py + bh <= sh - 4; py += dir * 2) {
				moveTo(px, py, sw, sh);
				if (!overlaps(sw, sh)) return;
			}
		}
		resetPosition();
	}

	private boolean overlaps(int sw, int sh) {
		float ax = x(sw), ay = y(sh), aw = w * scale.f(), ah = h * scale.f();
		for (Module m : Modules.ALL) {
			if (m == this || !(m instanceof HudModule) || !((HudModule) m).boxed()) continue;
			HudModule o = (HudModule) m;
			float bx = o.x(sw), by = o.y(sh);
			if (ax < bx + o.w * o.scale.f() + 2 && bx < ax + aw + 2 && ay < by + o.h * o.scale.f() + 2 && by < ay + ah + 2) return true;
		}
		// keep the hotbar clear
		return ay + ah > sh - 44 && ax < sw / 2f + 95 && ax + aw > sw / 2f - 95;
	}

	public float x(int screenW) {
		float bw = w * scale.f();
		float base = anchorX == 0 ? 0 : anchorX == 1 ? (screenW - bw) / 2 : screenW - bw;
		return Math.max(0, Math.min(screenW - bw, base + dx));
	}

	public float y(int screenH) {
		float bh = h * scale.f();
		float base = anchorY == 0 ? 0 : anchorY == 1 ? (screenH - bh) / 2 : screenH - bh;
		return Math.max(0, Math.min(screenH - bh, base + dy));
	}

	/** Moves the box so its top-left corner is at (px, py), and picks the closest screen side. */
	public void moveTo(float px, float py, int screenW, int screenH) {
		float bw = w * scale.f(), bh = h * scale.f();
		px = Math.max(0, Math.min(screenW - bw, px));
		py = Math.max(0, Math.min(screenH - bh, py));
		float cx = px + bw / 2, cy = py + bh / 2;
		anchorX = cx < screenW / 3f ? 0 : cx > screenW * 2 / 3f ? 2 : 1;
		anchorY = cy < screenH / 3f ? 0 : cy > screenH * 2 / 3f ? 2 : 1;
		dx = px - (anchorX == 0 ? 0 : anchorX == 1 ? (screenW - bw) / 2 : screenW - bw);
		dy = py - (anchorY == 0 ? 0 : anchorY == 1 ? (screenH - bh) / 2 : screenH - bh);
	}

	@Override
	public void reset() {
		super.reset();
		resetPosition();
	}

	public void resetPosition() {
		anchorX = defAnchorX;
		anchorY = defAnchorY;
		dx = defDx;
		dy = defDy;
	}

	/** False when this mod is on but doesn't show a box, so there is nothing to place in the HUD editor. */
	public boolean boxed() {
		return enabled();
	}

	/** Takes the box off the screen (Delete in the HUD editor); its settings and place are kept. */
	public void hide() {
		setEnabled(false);
	}

	/** False hides the box in game (it still shows, with sample data, in the HUD editor). */
	public boolean hasContent() {
		return true;
	}

	/** Draws at (0, 0) and sets w and h. "sample" is true in the HUD editor. */
	protected abstract void draw(Gfx g, boolean sample);

	public final void render(Gfx g, boolean sample) {
		if (!sample && !hasContent()) return;
		g.push(x(g.width()), y(g.height()), scale.f());
		draw(g, sample);
		g.pop();
		if (settle) {
			settle(g.width(), g.height());
			ClientConfig.changed();
		}
	}

	protected void box(Gfx g, int bw, int bh) {
		w = bw;
		h = bh;
		if (background.on()) g.round(0, 0, bw, bh, Style.hudBackground());
	}

	protected int color() {
		return text.get();
	}
}
