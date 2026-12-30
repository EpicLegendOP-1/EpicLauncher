package com.epicstudios.epiclauncher.client.ui;

import com.epicstudios.epiclauncher.Gfx;
import com.epicstudios.epiclauncher.Theme;
import com.epicstudios.epiclauncher.client.Epyc;
import com.epicstudios.epiclauncher.client.Game;
import com.epicstudios.epiclauncher.client.Key;
import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.Style;
import com.epicstudios.epiclauncher.client.mods.Emote;
import com.epicstudios.epiclauncher.client.mods.Emotes;

/** The emotes, each with a small figure that does it. One click starts one. */
public class EmotePage extends Canvas {
	private static final int CARD = 74, W = 5 * CARD + 17, H = 158, TOP = 32, HIGH = 104;
	private final long opened = System.nanoTime();

	public EmotePage() { super("Emotes", W, H); }

	@Override
	protected void paint(Gfx g) {
		Epyc.look();
		clearHits();
		g.round(-1, -1, W + 1, H + 1, Theme.alpha(Style.accent(), 0x50));
		g.round(0, 0, W, H, Style.bg());
		g.text("Emotes", 10, 11, 0xFFFFFFFF, false);
		String have = Epyc.known() ? Epyc.balance() + " Epyc" : "";
		g.text(have, W - 10 - g.textWidth(have), 11, Theme.MUTED, false);
		float t = (System.nanoTime() - opened) / 1e9f;
		for (int i = 0; i < Emotes.ALL.length; i++) {
			final Emote e = Emotes.ALL[i];
			int x = 10 + i * CARD, r = x + CARD - 3, price = Epyc.emote(e.id);
			boolean hover = over(x, TOP, r, TOP + HIGH);
			g.round(x, TOP, r, TOP + HIGH, hover ? Style.cardHover() : Style.card());
			if (hover) g.roundLine(x, TOP, r, TOP + HIGH, e.color);
			figure(g, e.pose(t), (x + r) / 2, TOP + 30, e.color);
			g.text(String.valueOf(i + 1), x + 5, TOP + 5, Theme.MUTED, false);
			g.text(e.name, (x + r - g.textWidth(e.name)) / 2, TOP + 78, 0xFFFFFFFF, false);
			String what = price == 0 ? "Play" : Epyc.sure("emote:" + e.id) ? "Buy?" : price + " Epyc";
			g.text(what, (x + r - g.textWidth(what)) / 2, TOP + 90, price == 0 ? Theme.GREEN : Theme.MUTED, false);
			hit(x, TOP, r, TOP + HIGH, b -> pick(e));
		}
		String note = Epyc.note();
		g.text(g.fit(note != null ? note : "Click one or press its number. Moving stops it.", W - 20), 10, H - 15, note == null ? Theme.MUTED : Epyc.bad() ? 0xFFFCA5A5 : Theme.GREEN, false);
	}

	private void pick(Emote e) {
		int price = Epyc.emote(e.id);
		if (price > 0) {
			Epyc.buy("emote:" + e.id, null, price);
			return;
		}
		Game.I.show(null);
		Modules.EMOTES.play(e);
	}

	/** The body as a few thick lines, seen from the front. y: the neck. */
	private static void figure(Gfx g, float[] p, int x, int y, int color) {
		int skin = 0xFFE0AC84, pants = Theme.mix(color, 0xFF14161C, 0.6f), arm = Theme.mix(color, 0xFF14161C, 0.25f);
		int[][] parts = {{Emote.RIGHT_LEG, 11, pants, 5}, {Emote.LEFT_LEG, 11, pants, 5}, {Emote.BODY, 12, color, 9}, {Emote.HEAD, -5, skin, 11}, {Emote.RIGHT_ARM, 9, arm, 4}, {Emote.LEFT_ARM, 9, arm, 4}};
		for (int[] part : parts) {
			int at = part[0];
			double a = p[at + 3], b = p[at + 4], c = p[at + 5];
			// where the middle of the part points: Minecraft's turns of (0, 1, 0)
			double dx = Math.cos(c) * Math.sin(b) * Math.sin(a) - Math.sin(c) * Math.cos(a), dy = Math.sin(c) * Math.sin(b) * Math.sin(a) + Math.cos(c) * Math.cos(a);
			double k = 1.5;
			for (int i = 0; i <= 12; i++) {
				double s = part[1] * i / 12.0;
				// the player looks at us, so their right arm (-x) is on our left
				int px = (int) Math.round(x + (p[at] + dx * s) * k - part[3] / 2.0), py = (int) Math.round(y + (p[at + 1] + dy * s) * k - part[3] / 2.0);
				boolean hand = i > 9 && (at == Emote.RIGHT_ARM || at == Emote.LEFT_ARM);
				g.fill(px, py, px + part[3], py + part[3], hand ? skin : part[2]);
			}
			if (at == Emote.HEAD) {
				int hx = (int) Math.round(x + (p[at] - dx * 4 - Math.sin(b) * 3) * k), hy = (int) Math.round(y + (p[at + 1] - dy * 4 + Math.sin(a) * 3) * k);
				g.fill(hx - 3, hy, hx - 1, hy + 2, 0xFF1B1D24);
				g.fill(hx + 1, hy, hx + 3, hy + 2, 0xFF1B1D24);
			}
		}
	}

	@Override public boolean onClick(double x, double y, int button) { return clickAt(canvasX(x), canvasY(y), button); }

	@Override
	public boolean onKey(Key.Press p) {
		if (!Modules.EMOTES.keys.get(0).matches(p)) return false;
		onClose();
		return true;
	}

	@Override
	public boolean onType(String text) {
		int i = text.length() == 1 ? text.charAt(0) - '1' : -1;
		if (i < 0 || i >= Emotes.ALL.length) return false;
		pick(Emotes.ALL[i]);
		return true;
	}

	@Override public void onClose() { Game.I.show(null); }
}
