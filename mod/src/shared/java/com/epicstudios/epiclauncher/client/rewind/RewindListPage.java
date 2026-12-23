package com.epicstudios.epiclauncher.client.rewind;

import com.epicstudios.epiclauncher.Gfx;
import com.epicstudios.epiclauncher.Theme;
import com.epicstudios.epiclauncher.client.Game;
import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.Style;
import com.epicstudios.epiclauncher.client.ui.Canvas;
import java.nio.file.Files;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Every recording and its clips. Opened from the main menu, the Epic Client menu or a key. */
public class RewindListPage extends Canvas {
	private static final int TOP = 40, BOTTOM = 30;
	private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM, HH:mm", Locale.ENGLISH);

	private final Object parent;
	private List<Recording> list;
	private Recording deleting;

	public RewindListPage(Object parent) {
		super("Epic Rewind", 480, 290);
		this.parent = parent;
	}

	@Override
	public void init() {
		super.init();
		if (list == null) {
			list = Recording.list();
			VideoFolder.refreshSoon();
		}
	}

	@Override
	protected void paint(Gfx g) {
		clearHits();
		scrollArea(TOP, ch - BOTTOM, cw - 13);
		g.round(-1, -1, cw + 1, ch + 1, Theme.alpha(Style.accent(), 0x50));
		g.round(0, 0, cw, ch, Style.bg());
		g.accentBar(2, 0, cw - 2, 2);
		g.image("textures/logo.png", 10, 11, 18, 18);
		g.text("EPIC", 33, 12, 0xFFFFFFFF, true);
		g.text("REWIND", 33, 21, Style.accent(), true);
		String hint = Game.I.inWorld() ? "Leave your world to edit" : "Pick a clip to open the editor";
		g.text(hint, cw - 12 - g.textWidth(hint), 16, Theme.MUTED, false);

		g.clip(0, TOP, cw, ch - BOTTOM);
		int y = TOP + 2 - Math.round(scroll);
		if (list.isEmpty()) empty(g);
		for (Recording r : list) y = card(g, r, y) + 6;
		contentH = y + Math.round(scroll) - TOP;
		g.endClip();
		scrollBar(g);

		button(g, "Back", 10, ch - 23, 60, 17, false);
		hit(10, ch - 23, 70, ch - 6, b -> onClose());
		if (Files.isDirectory(Exporter.folder())) {
			button(g, "My videos", 76, ch - 23, 70, 17, false);
			hit(76, ch - 23, 146, ch - 6, b -> Rewind.I.openFolder(Exporter.folder()));
		}
		long total = 0;
		for (Recording r : list) total += r.size();
		String size = list.size() + (list.size() == 1 ? " recording, " : " recordings, ") + mb(total);
		g.text(size, cw - 12 - g.textWidth(size), ch - 18, Theme.MUTED, false);
		if (deleting != null) confirm(g);
	}

	private void empty(Gfx g) {
		boolean on = Modules.REWIND.enabled();
		g.centeredText(on ? "Nothing recorded yet" : "Epic Rewind is off", cw / 2, 108, 0xFFFFFFFF);
		g.centeredText(on ? "Join a world and play. Press " + key(1) + " to clip the last seconds," : "Turn it on in the Epic Client menu to record", cw / 2, 126, Theme.MUTED);
		g.centeredText(on ? "or " + key(0) + " to start and stop a recording." : "your next world.", cw / 2, 138, Theme.MUTED);
	}

	private static String key(int i) {
		return Modules.REWIND.keys.get(i).label();
	}

	private static String mb(long bytes) {
		return bytes >= 1_000_000_000 ? String.format(Locale.ROOT, "%.1f GB", bytes / 1e9) : String.format(Locale.ROOT, "%.1f MB", bytes / 1e6);
	}

	private int card(Gfx g, final Recording r, int y) {
		Recording.Meta m = r.meta;
		// clips flow over as many lines as they need
		int x = 20, lines = m.clips.isEmpty() ? 0 : 1;
		for (Recording.Clip c : m.clips) {
			int w = chipWidth(g, c);
			if (x + w > cw - 28) {
				x = 20;
				lines++;
			}
			x += w + 4;
		}
		int h = 34 + lines * 19;
		if (y > ch - BOTTOM || y + h < TOP) return y + h;
		boolean ok = r.playable();
		g.round(10, y, cw - 18, y + h, Style.card());
		g.text(g.fit(m.world == null ? "World" : m.world, 210), 18, y + 7, ok ? 0xFFFFFFFF : Theme.MUTED, false);
		String info = DATE.format(Instant.ofEpochMilli(m.started).atZone(ZoneId.systemDefault())) + "   " + Recording.time(m.ticks) + "   " + mb(r.size())
			+ (ok ? "" : "   Minecraft " + m.minecraft);
		g.text(info, 18, y + 19, Theme.MUTED, false);
		int bx = cw - 26 - 50;
		if (ok) {
			button(g, "Edit", bx, y + 8, 50, 17, true);
			hitIn(bx, y + 8, bx + 50, y + 25, b -> open(r, null));
		} else {
			g.text("Open in " + m.minecraft, bx + 50 - g.textWidth("Open in " + m.minecraft), y + 12, Theme.MUTED, false);
			bx -= 30;
		}
		button(g, m.pinned ? "Kept" : "Keep", bx - 50, y + 8, 44, 17, false);
		hitIn(bx - 50, y + 8, bx - 6, y + 25, b -> {
			m.pinned = !m.pinned;
			r.save();
		});
		if (inView() && over(bx - 50, y + 8, bx - 6, y + 25)) tooltip = m.pinned ? "Click to let old sessions be cleaned up" : "Never clean up this session on its own";
		iconButton(g, "trash-2", bx - 70, y + 8, 17, 17, Theme.MUTED);
		hitIn(bx - 72, y + 8, bx - 54, y + 25, b -> deleting = r);
		x = 20;
		int cy = y + 32;
		for (final Recording.Clip c : m.clips) {
			int w = chipWidth(g, c);
			if (x + w > cw - 28) {
				x = 20;
				cy += 19;
			}
			if (ok) hitIn(x, cy, x + w, cy + 15, b -> open(r, c));
			boolean over = ok && inView() && over(x, cy, x + w, cy + 15);
			g.round(x, cy, x + w, cy + 15, over ? Style.cardHover() : 0x30FFFFFF);
			g.fill(x + 5, cy + 5, x + 9, cy + 10, Style.accent2());
			g.text(c.name, x + 13, cy + 4, Theme.TEXT, false);
			g.text(Recording.time(c.end - c.start), x + 18 + g.textWidth(c.name), cy + 4, Theme.MUTED, false);
			x += w + 4;
		}
		return y + h;
	}

	private static int chipWidth(Gfx g, Recording.Clip c) {
		return g.textWidth(c.name) + g.textWidth(Recording.time(c.end - c.start)) + 24;
	}

	private void confirm(Gfx g) {
		g.layer();
		g.fill(0, 0, cw, ch, 0xA0000000);
		int w = 230, x = (cw - w) / 2, y = 100;
		g.round(x, y, x + w, y + 74, Style.bg());
		g.roundLine(x, y, x + w, y + 74, Theme.alpha(Style.accent(), 0x80));
		g.centeredText("Delete this recording and its clips?", cw / 2, y + 14, 0xFFFFFFFF);
		g.centeredText("Exported videos stay.", cw / 2, y + 27, Theme.MUTED);
		clearHits();
		button(g, "Delete", x + 30, y + 46, 80, 17, true);
		hit(x + 30, y + 46, x + 110, y + 63, b -> {
			deleting.delete();
			list.remove(deleting);
			deleting = null;
		});
		button(g, "Cancel", x + 120, y + 46, 80, 17, false);
		hit(x + 120, y + 46, x + 200, y + 63, b -> deleting = null);
	}

	private void open(Recording r, Recording.Clip clip) {
		Object back = parent;
		if (Game.I.inWorld()) {
			// a replay needs the game to itself
			back = Rewind.I.leaveWorld();
			for (Recording fresh : Recording.list()) if (fresh.dir.equals(r.dir)) r = fresh;
		}
		EditorPage.open(new RewindListPage(back), r, clip);
	}

	@Override
	public boolean onClick(double x, double y, int button) {
		clickAt(canvasX(x), canvasY(y), button);
		return true;
	}

	@Override
	public void onClose() {
		Game.I.show(parent);
	}
}
