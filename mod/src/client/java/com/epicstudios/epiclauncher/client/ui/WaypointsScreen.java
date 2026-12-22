package com.epicstudios.epiclauncher.client.ui;

import com.epicstudios.epiclauncher.Gfx;
import com.epicstudios.epiclauncher.Theme;
import com.epicstudios.epiclauncher.client.ClientConfig;
import com.epicstudios.epiclauncher.client.Style;
import com.epicstudios.epiclauncher.client.Waypoints;
import com.epicstudios.epiclauncher.client.mods.VisualMods;
import com.epicstudios.epiclauncher.platform.Platform;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import net.minecraft.client.gui.screens.Screen;

/** Lists the waypoints of the current world: rename, recolour or delete them. */
public class WaypointsScreen extends Canvas {
	private static final int[] COLOURS = {0xFF8B5CF6, 0xFFEC4899, 0xFFF59E0B, 0xFFFACC15, 0xFF22C55E, 0xFF06B6D4, 0xFF3B82F6, 0xFFEF4444, 0xFFFFFFFF};
	private static final int ROWS = 9;
	private final Screen parent;
	private Waypoints.Point editing;
	private int scroll;

	public WaypointsScreen(Screen parent) {
		super("Waypoints", 360, 260);
		this.parent = parent;
	}

	private List<Waypoints.Point> list() {
		if (mc.level == null) return List.of();
		String w = VisualMods.WaypointsMod.world();
		return Waypoints.ALL.stream().filter(p -> p.world.equals(w)).toList();
	}

	@Override
	protected void paint(Gfx g) {
		g.round(0, 0, cw, ch, Style.bg());
		g.text("Waypoints", 12, 13, 0xFFFFFFFF, false);
		List<Waypoints.Point> l = list();
		if (mc.level == null) {
			g.centeredText("Join a world first to see its waypoints.", cw / 2, 110, Theme.MUTED);
		} else {
			button(g, "+ Add here", cw - 82, 8, 70, 17, true);
			if (l.isEmpty()) g.centeredText("No waypoints here yet.", cw / 2, 110, Theme.MUTED);
		}
		scroll = Math.max(0, Math.min(scroll, l.size() - ROWS));
		for (int i = scroll; i < Math.min(l.size(), scroll + ROWS); i++) {
			Waypoints.Point p = l.get(i);
			int y = 32 + (i - scroll) * 22;
			g.round(12, y, cw - 12, y + 19, over(12, y, cw - 12, y + 19) ? Style.cardHover() : Style.card());
			g.fill(17, y + 5, 26, y + 14, p.color);
			boolean ed = editing == p;
			g.text(g.fit(p.name, 130) + (ed && System.currentTimeMillis() / 500 % 2 == 0 ? "_" : ""), 32, y + 6, ed ? Style.accent() : Theme.TEXT, false);
			String at = (int) Math.floor(p.x) + ", " + (int) Math.floor(p.y) + ", " + (int) Math.floor(p.z);
			g.text(at, cw - 36 - g.textWidth(at), y + 6, Theme.MUTED, false);
			g.text("x", cw - 25, y + 5, over(cw - 31, y, cw - 14, y + 19) ? Theme.RED : Theme.MUTED, false);
		}
		g.text("Click a name to rename it, or its colour to change it.", 12, ch - 16, Theme.MUTED, false);
		button(g, "Done", cw - 62, ch - 22, 50, 16, false);
	}

	@Override
	protected boolean onClick(double x, double y, int button) {
		double cx = canvasX(x), cy = canvasY(y);
		editing = null;
		if (cy > ch - 22 && cx > cw - 62) {
			onClose();
			return true;
		}
		if (mc.level != null && cy >= 8 && cy < 25 && cx > cw - 82) {
			click();
			VisualMods.WaypointsMod.addHere();
			return true;
		}
		int row = (int) Math.floor((cy - 32) / 22) + scroll;
		List<Waypoints.Point> l = list();
		if (cy < 32 || row < scroll || row >= Math.min(l.size(), scroll + ROWS) || cx < 12 || cx > cw - 12) return false;
		Waypoints.Point p = l.get(row);
		click();
		if (cx > cw - 31) Waypoints.ALL.remove(p);
		else if (cx < 29) {
			int i = 0;
			while (i < COLOURS.length && COLOURS[i] != p.color) i++;
			p.color = COLOURS[(i + 1) % COLOURS.length];
		} else editing = p;
		ClientConfig.changed();
		return true;
	}

	@Override
	protected boolean onScroll(double x, double y, double amount) {
		scroll -= (int) Math.signum(amount);
		return true;
	}

	@Override
	protected boolean onType(String text) {
		if (editing == null || editing.name.length() > 24) return false;
		editing.name += text;
		ClientConfig.changed();
		return true;
	}

	@Override
	protected boolean onKey(int key, InputConstants.Key full) {
		if (editing == null) return false;
		if (key == InputConstants.KEY_BACKSPACE && !editing.name.isEmpty()) {
			editing.name = editing.name.substring(0, editing.name.length() - 1);
			ClientConfig.changed();
			return true;
		}
		if (key == InputConstants.KEY_RETURN || key == InputConstants.KEY_ESCAPE) {
			if (editing.name.isBlank()) editing.name = "Waypoint";
			editing = null;
			return true;
		}
		return false;
	}

	@Override
	public void onClose() {
		Platform.setScreen(parent);
	}
}
