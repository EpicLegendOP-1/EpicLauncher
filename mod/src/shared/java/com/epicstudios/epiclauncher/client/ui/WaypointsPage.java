package com.epicstudios.epiclauncher.client.ui;

import com.epicstudios.epiclauncher.Gfx;
import com.epicstudios.epiclauncher.Theme;
import com.epicstudios.epiclauncher.client.ClientConfig;
import com.epicstudios.epiclauncher.client.Game;
import com.epicstudios.epiclauncher.client.Key;
import com.epicstudios.epiclauncher.client.Style;
import com.epicstudios.epiclauncher.client.Waypoints;
import com.epicstudios.epiclauncher.client.mods.VisualMods;
import java.util.ArrayList;
import java.util.List;

/** Lists the waypoints of the current world: rename, recolour or delete them. */
public class WaypointsPage extends Canvas {
	private static final int[] COLOURS = {0xFF8B5CF6, 0xFFEC4899, 0xFFF59E0B, 0xFFFACC15, 0xFF22C55E, 0xFF06B6D4, 0xFF3B82F6, 0xFFEF4444, 0xFFFFFFFF};
	private final Object parent;
	private Waypoints.Point editing;

	public WaypointsPage(Object parent) {
		super("Waypoints", 360, 260);
		this.parent = parent;
	}

	private List<Waypoints.Point> list() {
		List<Waypoints.Point> l = new ArrayList<Waypoints.Point>();
		if (!Game.I.inWorld()) return l;
		String w = Game.I.world();
		for (Waypoints.Point p : Waypoints.ALL) if (p.world.equals(w)) l.add(p);
		return l;
	}

	@Override
	protected void paint(Gfx g) {
		clearHits();
		g.round(0, 0, cw, ch, Style.bg());
		g.text("Waypoints", 12, 13, 0xFFFFFFFF, false);
		List<Waypoints.Point> l = list();
		if (!Game.I.inWorld()) {
			g.centeredText("Join a world first to see its waypoints.", cw / 2, 110, Theme.MUTED);
		} else {
			button(g, "+ Add here", cw - 82, 8, 70, 17, true);
			hit(cw - 82, 8, cw - 12, 25, b -> VisualMods.WaypointsMod.addHere());
			if (l.isEmpty()) g.centeredText("No waypoints here yet.", cw / 2, 110, Theme.MUTED);
		}
		contentH = l.size() * 22;
		scrollArea(32, ch - 28, cw - 12);
		g.clip(0, viewTop, cw, viewBottom);
		for (int i = 0; i < l.size(); i++) {
			final Waypoints.Point p = l.get(i);
			int y = 32 + i * 22 - Math.round(scroll), right = cw - 18;
			if (y > viewBottom || y + 19 < viewTop) continue;
			g.round(12, y, right, y + 19, inView() && over(12, y, right, y + 19) ? Style.cardHover() : Style.card());
			g.fill(17, y + 5, 26, y + 14, p.color);
			boolean ed = editing == p;
			g.text(g.fit(p.name, 130) + (ed && System.currentTimeMillis() / 500 % 2 == 0 ? "_" : ""), 32, y + 6, ed ? Style.accent() : Theme.TEXT, false);
			String at = (int) Math.floor(p.x) + ", " + (int) Math.floor(p.y) + ", " + (int) Math.floor(p.z);
			g.text(at, right - 24 - g.textWidth(at), y + 6, Theme.MUTED, false);
			iconButton(g, "trash-2", right - 18, y + 2, 15, 15, Theme.MUTED);
			hitIn(12, y, right, y + 19, b -> editing = p);
			hitIn(12, y, 30, y + 19, b -> {
				int c = 0;
				while (c < COLOURS.length && COLOURS[c] != p.color) c++;
				p.color = COLOURS[(c + 1) % COLOURS.length];
				ClientConfig.changed();
			});
			hitIn(right - 20, y, right, y + 19, b -> {
				Waypoints.ALL.remove(p);
				ClientConfig.changed();
			});
		}
		g.endClip();
		scrollBar(g);
		g.text("Click a name to rename it, or its color to change it.", 12, ch - 16, Theme.MUTED, false);
		button(g, "Done", cw - 62, ch - 22, 50, 16, false);
		hit(cw - 62, ch - 22, cw - 12, ch - 6, b -> onClose());
	}

	@Override
	public boolean onClick(double x, double y, int button) {
		editing = null;
		return clickAt(canvasX(x), canvasY(y), button);
	}

	@Override
	public boolean onType(String text) {
		if (editing == null || editing.name.length() > 24) return false;
		editing.name += text;
		ClientConfig.changed();
		return true;
	}

	@Override
	public boolean onKey(Key.Press p) {
		if (editing == null) return false;
		if (p.code == Key.Press.BACKSPACE && !editing.name.isEmpty()) {
			editing.name = editing.name.substring(0, editing.name.length() - 1);
			ClientConfig.changed();
			return true;
		}
		if (p.code == Key.Press.ENTER || p.code == Key.Press.ESCAPE) {
			if (editing.name.trim().isEmpty()) editing.name = "Waypoint";
			editing = null;
			return true;
		}
		return false;
	}

	@Override
	public void onClose() {
		Game.I.show(parent);
	}
}
