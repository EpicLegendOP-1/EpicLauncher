package com.epicstudios.epiclauncher.client.ui;

import com.epicstudios.epiclauncher.Gfx;
import com.epicstudios.epiclauncher.Theme;
import com.epicstudios.epiclauncher.client.ClientConfig;
import com.epicstudios.epiclauncher.client.HudModule;
import com.epicstudios.epiclauncher.client.Module;
import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.Style;
import com.epicstudios.epiclauncher.platform.EpicScreen;
import com.epicstudios.epiclauncher.platform.Platform;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Drag HUD boxes around, scroll to resize them, right-click for their settings. */
public class HudEditor extends EpicScreen {
	private static final int SNAP = 4;
	private final Screen parent;
	private HudModule drag, hovered;
	private float grabX, grabY;
	private int lineX = -1, lineY = -1;

	public HudEditor(Screen parent) {
		super(Component.literal("Edit HUD"));
		this.parent = parent;
	}

	@Override
	protected boolean ownBackground() {
		return true;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	private HudModule at(double x, double y) {
		HudModule hit = null;
		for (Module m : Modules.ALL) {
			if (!(m instanceof HudModule h) || !m.enabled()) continue;
			float hx = h.x(width), hy = h.y(height);
			if (x >= hx && y >= hy && x < hx + h.w * h.scale.f() && y < hy + h.h * h.scale.f()) hit = h;
		}
		return hit;
	}

	@Override
	protected void paintBackground(Gfx g) {
		g.fill(0, 0, width, height, Minecraft.getInstance().level == null ? 0xFF14161C : 0x70000000);
		g.fill(width / 2, 0, width / 2 + 1, height, 0x18FFFFFF);
		g.fill(0, height / 2, width, height / 2 + 1, 0x18FFFFFF);
	}

	@Override
	protected void paintForeground(Gfx g) {
		if (drag != null) move();
		hovered = drag != null ? drag : at(mouseX, mouseY);
		for (Module m : Modules.ALL) {
			if (!(m instanceof HudModule h) || !m.enabled()) continue;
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
		String help = hovered == null ? "Drag to move, scroll to resize, right-click for settings. Esc when done."
			: hovered.name + "  " + hovered.scale.label();
		int tw = g.textWidth(help), cx = width / 2, cy = height / 2 - 8;
		g.round(cx - tw / 2 - 7, cy, cx + tw / 2 + 7, cy + 17, 0xD00B0C10);
		g.text(help, cx - tw / 2, cy + 5, Theme.TEXT, false);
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
			if (!(m instanceof HudModule o) || o == drag || !m.enabled()) continue;
			float ox = o.x(width), oy = o.y(height), ow = o.w * o.scale.f(), oh = o.h * o.scale.f();
			for (float t : new float[] {ox, ox + ow + SNAP, ox + ow - w, ox - w - SNAP}) if (lineX < 0 && Math.abs(x - t) < 2 && Math.abs(y - oy) < 80) x = t;
			for (float t : new float[] {oy, oy + oh + SNAP, oy + oh - h, oy - h - SNAP}) if (lineY < 0 && Math.abs(y - t) < 2 && Math.abs(x - ox) < 140) y = t;
		}
		drag.moveTo(x, y, width, height);
		ClientConfig.changed();
	}

	@Override
	protected boolean onClick(double x, double y, int button) {
		HudModule h = at(x, y);
		if (h == null) return false;
		if (button == 1) {
			Platform.setScreen(new EpicMenu(parent instanceof EpicMenu ? null : parent, h));
			return true;
		}
		drag = h;
		grabX = (float) x - h.x(width);
		grabY = (float) y - h.y(height);
		return true;
	}

	@Override
	protected boolean onRelease(double x, double y, int button) {
		drag = null;
		return false;
	}

	@Override
	protected boolean onScroll(double x, double y, double amount) {
		HudModule h = at(x, y);
		if (h == null) return false;
		float px = h.x(width), py = h.y(height);
		h.scale.set(h.scale.get() + Math.signum(amount) * 0.05);
		h.moveTo(px, py, width, height);
		ClientConfig.changed();
		return true;
	}

	@Override
	public void onClose() {
		ClientConfig.saveIfChanged();
		Platform.setScreen(parent);
	}
}
