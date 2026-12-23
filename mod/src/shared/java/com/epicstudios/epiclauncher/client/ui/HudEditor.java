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

/** Opened with Right Shift: the button in the middle leads to all mods. Drag HUD boxes around, scroll to resize them, right-click for their settings. */
public class HudEditor extends Page {
	private static final int SNAP = 4;
	private final Object parent;
	private HudModule drag, hovered;
	private float grabX, grabY;
	private int lineX = -1, lineY = -1;

	public HudEditor(Object parent) {
		super("Edit HUD");
		this.parent = parent;
	}

	private HudModule at(double x, double y) {
		HudModule hit = null;
		for (Module m : Modules.ALL) {
			if (!(m instanceof HudModule) || !m.enabled()) continue;
			HudModule h = (HudModule) m;
			float hx = h.x(width), hy = h.y(height);
			if (x >= hx && y >= hy && x < hx + h.w * h.scale.f() && y < hy + h.h * h.scale.f()) hit = h;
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
		hovered = drag != null ? drag : buttonAt(mouseX, mouseY) != 0 ? null : at(mouseX, mouseY);
		for (Module m : Modules.ALL) {
			if (!(m instanceof HudModule) || !m.enabled()) continue;
			HudModule h = (HudModule) m;
			h.render(g, true);
			int x = Math.round(h.x(width)), y = Math.round(h.y(height));
			int x1 = Math.round(x + h.w * h.scale.f()), y1 = Math.round(y + h.h * h.scale.f());
			g.roundLine(x - 1, y - 1, x1 + 1, y1 + 1, h == hovered ? Style.accent() : 0x50FFFFFF);
		}
		if (drag != null) {
			if (lineX >= 0) g.fill(lineX, 0, lineX + 1, height, Style.accent2());
			if (lineY >= 0) g.fill(0, lineY, width, lineY + 1, Style.accent2());
		}
		g.layer();
		if (drag == null) menuButtons(g);
		String help = hovered == null ? "Drag to move, scroll to resize, right-click for settings." : hovered.name + "  " + hovered.scale.label();
		int tw = g.textWidth(help), cx = width / 2, cy = height / 2 + 34;
		g.round(cx - tw / 2 - 7, cy, cx + tw / 2 + 7, cy + 15, 0xB00B0C10);
		g.text(help, cx - tw / 2, cy + 4, hovered == null ? Theme.MUTED : Theme.TEXT, false);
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
			if (!(m instanceof HudModule) || m == drag || !m.enabled()) continue;
			HudModule o = (HudModule) m;
			float ox = o.x(width), oy = o.y(height), ow = o.w * o.scale.f(), oh = o.h * o.scale.f();
			for (float t : new float[] {ox, ox + ow + SNAP, ox + ow - w, ox - w - SNAP}) if (lineX < 0 && Math.abs(x - t) < 2 && Math.abs(y - oy) < 80) x = t;
			for (float t : new float[] {oy, oy + oh + SNAP, oy + oh - h, oy - h - SNAP}) if (lineY < 0 && Math.abs(y - t) < 2 && Math.abs(x - ox) < 140) y = t;
		}
		drag.moveTo(x, y, width, height);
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
		HudModule h = at(x, y);
		if (h == null) return false;
		if (button == 1) {
			Game.I.show(new EpicMenu(parent, h));
			return true;
		}
		drag = h;
		grabX = (float) x - h.x(width);
		grabY = (float) y - h.y(height);
		return true;
	}

	@Override
	public boolean onRelease(double x, double y, int button) {
		drag = null;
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
