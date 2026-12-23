package com.epicstudios.epiclauncher.client.ui;

import com.epicstudios.epiclauncher.Gfx;
import com.epicstudios.epiclauncher.Theme;
import com.epicstudios.epiclauncher.client.ClientConfig;
import com.epicstudios.epiclauncher.client.EpicClient;
import com.epicstudios.epiclauncher.client.Game;
import com.epicstudios.epiclauncher.client.HudModule;
import com.epicstudios.epiclauncher.client.Key;
import com.epicstudios.epiclauncher.client.Module;
import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.Page;
import com.epicstudios.epiclauncher.client.Style;
import com.epicstudios.epiclauncher.client.rewind.Rewind;
import com.epicstudios.epiclauncher.client.rewind.RewindListPage;

/** Opened with Right Shift: the button in the middle leads to all mods. Drag HUD boxes around, pull a corner (or scroll) to resize them, double-click them for their settings. */
public class HudEditor extends Page {
	private static final int SNAP = 4;
	private final Object parent;
	private HudModule drag, hovered;
	private float grabX, grabY;
	private int lineX = -1, lineY = -1;
	/** The box whose corner is being pulled, and that corner: bit 0 = right, bit 1 = bottom. */
	private HudModule sizing;
	private int corner;
	private HudModule clicked;
	private long clickedAt;
	private double clickX, clickY;
	/** The opposite corner, which stays where it is. */
	private float fixedX, fixedY;

	public HudEditor(Object parent) {
		super("Edit HUD");
		this.parent = parent;
	}

	private HudModule at(double x, double y) {
		HudModule hit = null;
		for (Module m : Modules.ALL) {
			if (!(m instanceof HudModule) || !((HudModule) m).boxed()) continue;
			HudModule h = (HudModule) m;
			float hx = h.x(width), hy = h.y(height);
			if (x >= hx && y >= hy && x < hx + h.w * h.scale.f() && y < hy + h.h * h.scale.f()) hit = h;
		}
		return hit;
	}

	/** The box with a corner handle under the mouse, or null. Sets "corner". */
	private HudModule cornerAt(double x, double y) {
		HudModule hit = null;
		for (Module m : Modules.ALL) {
			if (!(m instanceof HudModule) || !((HudModule) m).boxed()) continue;
			HudModule h = (HudModule) m;
			float x0 = h.x(width), y0 = h.y(height), w = h.w * h.scale.f(), bh = h.h * h.scale.f();
			for (int c = 0; c < 4; c++) {
				double ox = (c & 1) == 0 ? x0 - x : x - x0 - w, oy = (c & 2) == 0 ? y0 - y : y - y0 - bh;
				if (ox < -4 || oy < -4 || ox > 5 || oy > 5) continue;
				hit = h;
				corner = c;
			}
		}
		return hit;
	}

	@Override
	public boolean clear() {
		return true;
	}

	@Override
	public void paintBackground(Gfx g) {
		g.fill(0, 0, width, height, Game.I.inWorld() ? 0x70000000 : 0xFF14161C);
		g.fill(width / 2, 0, width / 2 + 1, height, 0x18FFFFFF);
		g.fill(0, height / 2, width, height / 2 + 1, 0x18FFFFFF);
	}

	@Override
	public void paintForeground(Gfx g) {
		if (drag != null) move();
		if (sizing != null) resize();
		boolean free = drag == null && sizing == null && buttonAt(mouseX, mouseY) == 0;
		HudModule onCorner = sizing != null ? sizing : free ? cornerAt(mouseX, mouseY) : null;
		hovered = drag != null ? drag : onCorner != null ? onCorner : free ? at(mouseX, mouseY) : null;
		for (Module m : Modules.ALL) {
			if (!(m instanceof HudModule) || !((HudModule) m).boxed()) continue;
			HudModule h = (HudModule) m;
			h.render(g, true);
			int x = Math.round(h.x(width)), y = Math.round(h.y(height));
			int x1 = Math.round(x + h.w * h.scale.f()), y1 = Math.round(y + h.h * h.scale.f());
			g.roundLine(x - 1, y - 1, x1 + 1, y1 + 1, h == hovered ? Style.accent() : 0x50FFFFFF);
			for (int c = 0; c < 4; c++) handle(g, (c & 1) == 0 ? x : x1, (c & 2) == 0 ? y : y1, h == hovered, h == onCorner && c == corner);
		}
		if (drag != null) {
			if (lineX >= 0) g.fill(lineX, 0, lineX + 1, height, Style.accent2());
			if (lineY >= 0) g.fill(0, lineY, width, lineY + 1, Style.accent2());
		}
		g.layer();
		if (drag == null && sizing == null) menuButtons(g);
		String help = hovered == null ? "Drag to move, pull a corner to resize, double-click for settings." : hovered.name + "  " + hovered.scale.label();
		int tw = g.textWidth(help), cx = width / 2, cy = height / 2 + 34;
		g.round(cx - tw / 2 - 7, cy, cx + tw / 2 + 7, cy + 15, 0xB00B0C10);
		g.text(help, cx - tw / 2, cy + 4, hovered == null ? Theme.MUTED : Theme.TEXT, false);
	}

	private static void handle(Gfx g, int x, int y, boolean lit, boolean active) {
		int r = active ? 4 : 3;
		g.fill(x - r, y - r, x + r, y + r, lit ? Style.accent() : 0x90101218);
		g.fill(x - r + 1, y - r + 1, x + r - 1, y + r - 1, lit ? 0xFFFFFFFF : 0xC0FFFFFF);
	}

	private static final int BIG_W = 132, BIG_H = 26, SMALL_H = 17;

	/** 1 Epic Client, 2 Epic Rewind, 3 done, 0 nothing. */
	private int buttonAt(double x, double y) {
		int bx = (width - BIG_W) / 2, by = height / 2 - 20;
		if (x < bx || x >= bx + BIG_W) return 0;
		if (y >= by && y < by + BIG_H) return 1;
		if (y < by + BIG_H + 4 || y >= by + BIG_H + 4 + SMALL_H) return 0;
		return Rewind.I != null && x < bx + BIG_W / 2 + 1 ? 2 : 3;
	}

	private void menuButtons(Gfx g) {
		int over = buttonAt(mouseX, mouseY), x = (width - BIG_W) / 2, y = height / 2 - 20;
		g.round(x - 1, y - 1, x + BIG_W + 1, y + BIG_H + 1, over == 1 ? 0xFFFFFFFF : Style.accent());
		g.round(x, y, x + BIG_W, y + BIG_H, over == 1 ? Style.accent() : 0xF0101218);
		g.image("textures/logo.png", x + 22, y + 5, 16, 16);
		g.text("Epic Client", x + 45, y + 9, 0xFFFFFFFF, true);
		y += BIG_H + 4;
		if (Rewind.I != null) {
			small(g, "Epic Rewind", x, y, BIG_W / 2 + 6, over == 2);
			small(g, "Done", x + BIG_W / 2 + 10, y, BIG_W / 2 - 10, over == 3);
		} else small(g, "Done", x, y, BIG_W, over == 3);
	}

	private static void small(Gfx g, String label, int x, int y, int w, boolean over) {
		g.round(x, y, x + w, y + SMALL_H, over ? 0xF02C313A : 0xE0101218);
		g.roundLine(x, y, x + w, y + SMALL_H, over ? Style.accent() : 0x50FFFFFF);
		g.text(label, x + (w - g.textWidth(label)) / 2, y + 5, 0xFFFFFFFF, false);
	}

	private void move() {
		float w = drag.w * drag.scale.f(), h = drag.h * drag.scale.f();
		float x = mouseX - grabX, y = mouseY - grabY;
		lineX = lineY = -1;
		// snap to the screen edges and centre, then to the other boxes
		float[] xs = {SNAP, width / 2f - w / 2, width - w - SNAP}, ys = {SNAP, height / 2f - h / 2, height - h - SNAP};
		for (int i = 0; i < 3; i++) {
			if (Math.abs(x - xs[i]) < 3) {
				x = xs[i];
				if (i == 1) lineX = width / 2;
			}
			if (Math.abs(y - ys[i]) < 3) {
				y = ys[i];
				if (i == 1) lineY = height / 2;
			}
		}
		for (Module m : Modules.ALL) {
			if (!(m instanceof HudModule) || m == drag || !((HudModule) m).boxed()) continue;
			HudModule o = (HudModule) m;
			float ox = o.x(width), oy = o.y(height), ow = o.w * o.scale.f(), oh = o.h * o.scale.f();
			for (float t : new float[] {ox, ox + ow + SNAP, ox + ow - w, ox - w - SNAP}) if (lineX < 0 && Math.abs(x - t) < 2 && Math.abs(y - oy) < 80) x = t;
			for (float t : new float[] {oy, oy + oh + SNAP, oy + oh - h, oy - h - SNAP}) if (lineY < 0 && Math.abs(y - t) < 2 && Math.abs(x - ox) < 140) y = t;
		}
		drag.moveTo(x, y, width, height);
		ClientConfig.changed();
	}

	/** Follows the mouse along the box's diagonal, and never grows past the edge of the screen. */
	private void resize() {
		boolean right = (corner & 1) != 0, bottom = (corner & 2) != 0;
		float w = sizing.w, h = sizing.h;
		float px = right ? mouseX - grabX - fixedX : fixedX - mouseX + grabX, py = bottom ? mouseY - grabY - fixedY : fixedY - mouseY + grabY;
		double s = (px * w + py * h) / (w * w + h * h);
		s = Math.min(s, Math.min((right ? width - fixedX : fixedX) / w, (bottom ? height - fixedY : fixedY) / h));
		sizing.scale.set(s);
		s = sizing.scale.get();
		sizing.moveTo((float) (right ? fixedX : fixedX - w * s), (float) (bottom ? fixedY : fixedY - h * s), width, height);
		ClientConfig.changed();
	}

	@Override
	public boolean onClick(double x, double y, int button) {
		int b = buttonAt(x, y);
		if (b != 0) {
			if (Style.SOUNDS.on()) Game.I.sound("click");
			if (b == 1) Game.I.show(new EpicMenu(parent));
			else if (b == 2) Game.I.show(new RewindListPage(this));
			else onClose();
			return true;
		}
		HudModule h = cornerAt(x, y);
		if (h == null) h = at(x, y);
		long now = System.currentTimeMillis();
		boolean twice = h != null && h == clicked && now - clickedAt < 400 && Math.abs(x - clickX) + Math.abs(y - clickY) < 5;
		clicked = button == 0 ? h : null;
		clickedAt = now;
		clickX = x;
		clickY = y;
		if (h != null && (button == 1 || button == 0 && twice)) {
			drag = sizing = null;
			Game.I.show(new EpicMenu(parent, h));
			return true;
		}
		h = button == 0 ? cornerAt(x, y) : null;
		if (h != null) {
			float x0 = h.x(width), y0 = h.y(height), x1 = x0 + h.w * h.scale.f(), y1 = y0 + h.h * h.scale.f();
			boolean right = (corner & 1) != 0, bottom = (corner & 2) != 0;
			fixedX = right ? x0 : x1;
			fixedY = bottom ? y0 : y1;
			grabX = (float) x - (right ? x1 : x0);
			grabY = (float) y - (bottom ? y1 : y0);
			sizing = h;
			return true;
		}
		h = at(x, y);
		if (h == null) return false;
		drag = h;
		grabX = (float) x - h.x(width);
		grabY = (float) y - h.y(height);
		return true;
	}

	@Override
	public boolean onRelease(double x, double y, int button) {
		drag = sizing = null;
		return false;
	}

	@Override
	public boolean onScroll(double x, double y, double amount) {
		HudModule h = at(x, y);
		if (h == null) return false;
		float px = h.x(width), py = h.y(height);
		h.scale.set(h.scale.get() + Math.signum(amount) * 0.05);
		h.moveTo(px, py, width, height);
		ClientConfig.changed();
		return true;
	}

	@Override
	public boolean onKey(Key.Press p) {
		if (!EpicClient.MENU_KEY.matches(p)) return false;
		onClose();
		return true;
	}

	@Override
	public void onClose() {
		ClientConfig.saveIfChanged();
		Game.I.show(parent);
	}
}
