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

/**
 * The emote wheel. The mouse picks by its direction from the middle, and so do W, A, S and D: A and D go round, W and S go up
 * and down. A click, Enter, E or Escape plays the picked emote. Escape without a pick, or the emote key, only closes the wheel.
 */
public class EmotePage extends Canvas {
	private static final int SIZE = 292, C = SIZE / 2, OUT = 142, IN = 68, N = Emotes.ALL.length;
	private static final double SLICE = 2 * Math.PI / N;
	/** The one picked the last time, where W, A, S and D begin. */
	private static int last;

	private final long opened = System.nanoTime();
	/** -1 before the player picked one. */
	private int pick = -1;
	/** When it was picked, for the figure in the middle to begin its move from the start. */
	private long since = opened;
	private double oldX = Double.NaN, oldY;
	private final float[] glow = new float[N];

	public EmotePage() { super("Emotes", SIZE, SIZE); }

	/** The slice in this direction. 0 is at the top, and they go round with the clock. */
	private static int slice(double dx, double dy) { return (int) Math.floorMod(Math.round(Math.atan2(dx, -dy) / SLICE), (long) N); }

	private void pick(int i) {
		if (i == pick) return;
		pick = last = i;
		since = System.nanoTime();
		click();
	}

	@Override
	protected void paint(Gfx g) {
		Epyc.look();
		clearHits();
		// the mouse only counts when it moves, so that it doesn't undo what the keys picked
		if (mx != oldX || my != oldY) {
			double dx = mx - C, dy = my - C;
			if (!Double.isNaN(oldX) && dx * dx + dy * dy > 26 * 26) pick(slice(dx, dy));
			oldX = mx;
			oldY = my;
		}
		wheel(g);
		float t = (System.nanoTime() - opened) / 1e9f;
		for (int i = 0; i < N; i++) {
			Emote e = Emotes.ALL[i];
			boolean on = i == pick;
			glow[i] += ((on ? 1 : 0) - glow[i]) * Math.min(1, dt * 14);
			double a = i * SLICE, r = (OUT + IN) / 2.0 + 2 + 3 * glow[i];
			int x = (int) Math.round(C + Math.sin(a) * r), y = (int) Math.round(C - Math.cos(a) * r), price = Epyc.emote(e.id);
			figure(g, e, e.pose(on ? (System.nanoTime() - since) / 1e9 % e.seconds : (t * 0.6 + i) % e.seconds), x, y + (price > 0 ? 9 : 13), 0.72 + 0.1 * glow[i], price > 0 && !on);
			if (price > 0) small(g, String.valueOf(price), x, y + 13, on ? 0xFFFFFFFF : Theme.MUTED);
		}
		middle(g);
	}

	/** The ring in rows of one pixel, and the picked slice in its color. */
	private void wheel(Gfx g) {
		int ring = Style.bg(), hole = Theme.alpha(Style.bg(), 0xF2), edge = Theme.alpha(Style.accent(), 0x90);
		int color = pick < 0 ? 0 : Emotes.ALL[pick].color;
		double from = pick * SLICE - SLICE / 2, ax = Math.sin(from), ay = -Math.cos(from), bx = Math.sin(from + SLICE), by = -Math.cos(from + SLICE);
		for (int y = -OUT; y < OUT; y++) {
			double h = y + 0.5;
			int out = (int) Math.round(Math.sqrt(OUT * OUT - h * h)), in = Math.abs(h) < IN ? (int) Math.round(Math.sqrt(IN * IN - h * h)) : 0;
			g.fill(C - out, C + y, C - in, C + y + 1, ring);
			g.fill(C + in, C + y, C + out, C + y + 1, ring);
			if (in > 0) g.fill(C - in, C + y, C + in, C + y + 1, hole);
			int o = Math.abs(h) < OUT - 1 ? (int) Math.round(Math.sqrt((OUT - 1) * (OUT - 1) - h * h)) : 0;
			g.fill(C - out, C + y, C - Math.min(o, out - 1), C + y + 1, edge);
			g.fill(C + Math.min(o, out - 1), C + y, C + out, C + y + 1, edge);
			if (pick < 0) continue;
			// the part of this row between the two sides of the slice
			double left = -out, right = out;
			if (ay * left - ax * h > 0 && ay * right - ax * h > 0 || by * left - bx * h < 0 && by * right - bx * h < 0) continue;
			if (ay > 1e-9) right = Math.min(right, ax * h / ay);
			else if (ay < -1e-9) left = Math.max(left, ax * h / ay);
			if (by > 1e-9) left = Math.max(left, bx * h / by);
			else if (by < -1e-9) right = Math.min(right, bx * h / by);
			for (int side = -1; side < 2; side += 2) {
				int x0 = (int) Math.round(Math.max(left, side < 0 ? -out : in)), x1 = (int) Math.round(Math.min(right, side < 0 ? -in : out));
				if (x0 < x1) g.fill(C + x0, C + y, C + x1, C + y + 1, Theme.alpha(color, 0x58));
			}
		}
		for (int i = 0; i < N; i++) { // the lines between the slices
			double a = (i + 0.5) * SLICE, sx = Math.sin(a), sy = -Math.cos(a);
			for (int r = IN + 1; r < OUT - 1; r += 2) {
				int x = (int) Math.round(C + sx * r), y = (int) Math.round(C + sy * r);
				g.fill(x, y, x + 1, y + 1, 0x38FFFFFF);
			}
		}
	}

	/** The picked emote in large, with its name, its price and what to press. */
	private void middle(Gfx g) {
		String note = Epyc.note();
		if (pick < 0) {
			centered(g, "Emotes", C - 22, 0xFFFFFFFF);
			centered(g, "Move the mouse", C - 6, Theme.MUTED);
			centered(g, "or press W A S D", C + 5, Theme.MUTED);
			if (Epyc.known()) centered(g, Epyc.balance() + " Epyc", C + 24, Style.accent());
			return;
		}
		Emote e = Emotes.ALL[pick];
		int price = Epyc.emote(e.id);
		figure(g, e, e.pose((System.nanoTime() - since) / 1e9 % e.seconds), C, C + 2, e.id.equals("sword") || e.id.equals("flip") || e.id.equals("power") ? 1.05 : 1.3, false);
		centered(g, e.name, C + 9, 0xFFFFFFFF);
		centered(g, price == 0 ? "Enter, E or Esc" : Epyc.sure("emote:" + e.id) ? "Again to buy it" : price + " Epyc", C + 21, price == 0 ? Theme.GREEN : 0xFFFFD23F);
		if (note != null) {
			String[] words = note.split(" ");
			StringBuilder line = new StringBuilder();
			int y = C + 33;
			for (String w : words) {
				if (line.length() > 0 && g.textWidth(line + " " + w) > 104 && y < C + 43) {
					centered(g, line.toString(), y, Epyc.bad() ? 0xFFFCA5A5 : Theme.GREEN);
					line.setLength(0);
					y += 10;
				}
				line.append(line.length() > 0 ? " " : "").append(w);
			}
			centered(g, g.fit(line.toString(), 84), y, Epyc.bad() ? 0xFFFCA5A5 : Theme.GREEN);
		} else if (price > 0) centered(g, Epyc.known() ? "You have " + Epyc.balance() : "Enter to buy", C + 33, Theme.MUTED);
	}

	private static void centered(Gfx g, String s, int y, int argb) { g.text(s, C - g.textWidth(s) / 2, y, argb, false); }

	/** Text at three quarters of its size. */
	private static void small(Gfx g, String s, int x, int y, int argb) {
		g.push(x - g.textWidth(s) * 0.375f, y, 0.75f);
		g.text(s, 0, 0, argb, false);
		g.pop();
	}

	/** Plays the picked emote, or buys it: the first time asks, the second time does it. */
	private void go() {
		if (pick < 0) return;
		Emote e = Emotes.ALL[pick];
		int price = Epyc.emote(e.id);
		if (price > 0) {
			Epyc.buy("emote:" + e.id, null, price);
			return;
		}
		Game.I.show(null);
		Modules.EMOTES.play(e);
	}

	/** The body as a few thick lines, seen from the front. y: the ground, k: pixels for a sixteenth of a block. */
	private static void figure(Gfx g, Emote e, float[] p, int x, int y, double k, boolean dim) {
		int back = Style.bg() | 0xFF000000, color = dim ? Theme.mix(e.color, back, 0.6f) : e.color, skin = dim ? Theme.mix(0xFFE0AC84, back, 0.6f) : 0xFFE0AC84;
		int pants = Theme.mix(color, 0xFF14161C, 0.6f), arm = Theme.mix(color, 0xFF14161C, 0.25f);
		double top = y - 24 * k;
		int[][] parts = {{Emote.RIGHT_LEG, 11, pants, 4}, {Emote.LEFT_LEG, 11, pants, 4}, {Emote.BODY, 12, color, 7}, {Emote.HEAD, -6, skin, 8}, {Emote.RIGHT_ARM, 9, arm, 3}, {Emote.LEFT_ARM, 9, arm, 3}};
		for (int[] part : parts) {
			int at = part[0], wide = (int) Math.max(1, Math.round(part[3] * k)), steps = (int) Math.max(4, Math.round(Math.abs(part[1]) * k / Math.max(1, wide * 0.5)));
			double a = p[at + 3], b = p[at + 4], c = p[at + 5];
			// where the middle of the part points: Minecraft's turns of (0, 1, 0)
			double dx = Math.cos(c) * Math.sin(b) * Math.sin(a) - Math.sin(c) * Math.cos(a), dy = Math.sin(c) * Math.sin(b) * Math.sin(a) + Math.cos(c) * Math.cos(a);
			boolean limb = at == Emote.RIGHT_ARM || at == Emote.LEFT_ARM;
			for (int i = 0; i <= steps; i++) {
				double s = part[1] * i / (double) steps;
				// the player looks at us, so their right arm (-x) is on our left
				int px = (int) Math.round(x + (p[at] + dx * s) * k - wide / 2.0), py = (int) Math.round(top + (p[at + 1] + dy * s) * k - wide / 2.0);
				g.fill(px, py, px + wide, py + wide, limb && s > 7 ? skin : part[2]);
			}
			if (at == Emote.HEAD) {
				// where the face looks: the turns of (0, 0, -1)
				double fx = -(Math.cos(c) * Math.sin(b) * Math.cos(a) + Math.sin(c) * Math.sin(a)), fy = -(Math.sin(c) * Math.sin(b) * Math.cos(a) - Math.cos(c) * Math.sin(a)), fz = -Math.cos(b) * Math.cos(a);
				if (fz > 0.2) continue;
				int eye = k > 1 ? 2 : 1, hx = (int) Math.round(x + (p[at] - dx * 4 + fx * 3) * k), hy = (int) Math.round(top + (p[at + 1] - dy * 4 + fy * 3) * k);
				g.fill(hx - eye - (eye > 1 ? 1 : 0), hy, hx - (eye > 1 ? 1 : 0), hy + eye, 0xFF1B1D24);
				g.fill(hx + 1, hy, hx + 1 + eye, hy + eye, 0xFF1B1D24);
			}
		}
		if (p.length <= Emote.SWORD) return;
		double[] s = Emote.blade(p);
		int n = (int) Math.round(Math.hypot(s[2] - s[0], s[3] - s[1]) * k), wide = (int) Math.max(1, Math.round(2.4 * k));
		for (int i = 0; i <= n; i++) {
			double f = i / (double) Math.max(1, n), px = x + (s[0] + (s[2] - s[0]) * f) * k, py = top + (s[1] + (s[3] - s[1]) * f) * k;
			if (py >= y) continue; // in the ground
			boolean guard = f > 0.24 && f < 0.32;
			int w = guard ? wide * 3 : f < 0.24 ? Math.max(1, wide / 2) : wide, c = guard ? 0xFF2A8FA3 : f < 0.24 ? 0xFF7A4B24 : 0xFF8FF6FF;
			g.fill((int) Math.round(px - w / 2.0), (int) Math.round(py), (int) Math.round(px - w / 2.0) + w, (int) Math.round(py) + 1, dim ? Theme.mix(c, back, 0.6f) : c);
		}
	}

	@Override
	public boolean onClick(double x, double y, int button) {
		if (button != 0) {
			Game.I.show(null);
			return true;
		}
		double dx = canvasX(x) - C, dy = canvasY(y) - C, far = dx * dx + dy * dy;
		if (far > IN * IN && far < OUT * OUT) pick(slice(dx, dy));
		else if (far >= OUT * OUT) return true;
		go();
		return true;
	}

	@Override
	public boolean onScroll(double x, double y, double amount) {
		if (amount != 0) pick(Math.floorMod((pick < 0 ? last : pick) + (amount > 0 ? -1 : 1), N));
		return true;
	}

	@Override
	public boolean onKey(Key.Press p) {
		if (p.code == Key.Press.ENTER || p.code == 'E') go();
		else if (p.code == 'W' || p.code == 'S') pick(vertical(p.code == 'W'));
		else if (p.code == 'A' || p.code == Key.Press.LEFT) pick(pick < 0 ? last : Math.floorMod(pick - 1, N));
		else if (p.code == 'D' || p.code == Key.Press.RIGHT) pick(pick < 0 ? last : (pick + 1) % N);
		else if (Modules.EMOTES.keys.get(0).matches(p)) Game.I.show(null);
		else return false;
		return true;
	}

	/** The next one up or down on the side of the wheel where the picked one is. */
	private int vertical(boolean up) {
		int i = pick < 0 ? up ? 0 : N / 2 : pick;
		if (pick < 0 || i == 0 && up) return i;
		boolean right = i <= N / 2;
		if (up) return right ? i - 1 : (i + 1) % N;
		return i == N / 2 || i == (N + 1) / 2 ? i : right ? i + 1 : i - 1;
	}

	/** Escape plays the picked emote. It never buys one. */
	@Override
	public void onClose() {
		if (pick >= 0 && Epyc.emote(Emotes.ALL[pick].id) == 0) go();
		else Game.I.show(null);
	}
}
