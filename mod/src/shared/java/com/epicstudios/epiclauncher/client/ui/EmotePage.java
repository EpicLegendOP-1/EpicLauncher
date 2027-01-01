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
import java.util.ArrayList;
import java.util.List;

/**
 * The emote wheel: eight slices with the emotes the player has, and more pages if there are more. It only picks; emotes are
 * bought on the Cosmetics page. The mouse picks by its direction from the middle, and so do W, A, S and D, which go around or up
 * and down. A click, Enter, E or Escape plays the picked emote, and the keys 1 to 8 play theirs at once. A right click or the
 * mouse wheel turns the page. Escape without a pick, or the emote key, only closes the wheel.
 */
public class EmotePage extends Canvas {
	private static final int SIZE = 300, C = SIZE / 2, OUT = 148, N = 8;
	private static final double SLICE = 2 * Math.PI / N;
	/** The ones from the last time: the page, and where W, A, S and D begin. */
	private static int page, last;

	private final long opened = System.nanoTime();
	private List<Emote> mine = new ArrayList<Emote>();
	/** -1 before the player picked one. */
	private int pick = -1;
	/** When it was picked, for the figure to begin its move from the start. */
	private long since = opened;
	private double oldX = Double.NaN, oldY;
	private final float[] glow = new float[N];

	public EmotePage() { super("Emotes", SIZE, SIZE); }

	/** The slice in this direction. 0 is at the top, and they go round with the clock. */
	private static int slice(double dx, double dy) { return (int) Math.floorMod(Math.round(Math.atan2(dx, -dy) / SLICE), (long) N); }

	private int pages() { return Math.max(1, (mine.size() + N - 1) / N); }

	private Emote at(int slice) {
		int i = page * N + slice;
		return slice < 0 || i >= mine.size() ? null : mine.get(i);
	}

	private void pick(int i) {
		if (i == pick) return;
		pick = last = i;
		since = System.nanoTime();
		if (at(i) != null) click();
	}

	private void turn(int by) {
		if (pages() < 2) return;
		page = Math.floorMod(page + by, pages());
		since = System.nanoTime();
		click();
	}

	@Override
	protected void paint(Gfx g) {
		Epyc.look();
		mine = new ArrayList<Emote>();
		for (Emote e : Emotes.ALL) if (Epyc.emote(e.id) == 0) mine.add(e);
		page = Math.min(page, pages() - 1);
		// the mouse only counts when it moves, so that it doesn't undo what the keys picked
		if (mx != oldX || my != oldY) {
			double dx = mx - C, dy = my - C;
			if (!Double.isNaN(oldX) && dx * dx + dy * dy > 20 * 20) pick(slice(dx, dy));
			oldX = mx;
			oldY = my;
		}
		g.icon("wheel", 0, 0, SIZE, 0xD00D0C14);
		float t = (System.nanoTime() - opened) / 1e9f;
		for (int i = 0; i < N; i++) {
			Emote e = at(i);
			boolean on = i == pick;
			glow[i] += ((on ? 1 : 0) - glow[i]) * (Style.ANIMATIONS.on() ? Math.min(1, dt * 14) : 1);
			if (e != null) g.icon("wheel-" + i, 0, 0, SIZE, Theme.alpha(e.color(), 0x26 + (int) (0xD9 * glow[i])));
			else if (glow[i] > 0.05f) g.icon("wheel-" + i, 0, 0, SIZE, Theme.alpha(0xFFFFFF, (int) (0x1C * glow[i])));
			if (e == null) continue;
			double a = i * SLICE, r = 101 + 3 * glow[i];
			int x = (int) Math.round(C + Math.sin(a) * r), y = (int) Math.round(C - Math.cos(a) * r);
			boolean tall = e.id.equals("sword") || e.id.equals("flip") || e.id.equals("power") || e.id.equals("orb");
			Figure.draw(g, e, on ? (System.nanoTime() - since) / 1e9 : t * 0.5 + 0.8 + i * 0.6, x, y + 17, (tall ? 1.0 : 1.25) + 0.15 * glow[i], 0.62f + 0.38f * glow[i]);
			g.layer();
			label(g, e.name, x, y + 20, on ? 0xFFFFFFFF : 0xFFB9BBC9);
		}
		middle(g);
	}

	private void middle(Gfx g) {
		if (mine.isEmpty()) {
			g.round(C - 92, C - 31, C + 92, C + 31, 0xF0100E18);
			centered(g, Epyc.known() ? "You have no emotes yet" : "Loading your emotes", C - 22, 0xFFFFFFFF);
			centered(g, "Buy one, or win one in a crate", C - 8, Theme.MUTED);
			button(g, "Get emotes", C - 45, C + 7, 90, 16, true);
			return;
		}
		Emote e = at(pick);
		if (e != null) {
			centered(g, e.rarityName(), C - 4, e.color());
		} else if (pages() > 1) centered(g, (page + 1) + " / " + pages(), C - 4, Theme.MUTED);
		if (pages() < 2) return;
		// the next page, at the corner like a key
		int x = SIZE - 52, y = SIZE - 24;
		boolean hover = over(x, y, SIZE, SIZE - 4);
		g.round(x, y, SIZE, SIZE - 4, hover ? 0xFF4BB4FF : 0xFF1D8FE8);
		g.text((page + 1) + "/" + pages(), x + 5, y + 6, 0xFFFFFFFF, false);
		g.icon("arrow-right-to-line", x + 23, y + 4, 12, 0xFFFFFFFF);
		g.icon("mouse", x + 36, y + 4, 12, 0xFFFFFFFF);
	}

	private static void centered(Gfx g, String s, int y, int argb) { g.text(s, C - g.textWidth(s) / 2, y, argb, false); }

	/** A name with a shadow all around, so that it can be read over the figure. */
	private static void label(Gfx g, String s, int x, int y, int argb) {
		float k = Math.min(1, 62f / g.textWidth(s));
		g.push(x - g.textWidth(s) * k / 2, y, k);
		g.text(s, 0, 0, argb, true);
		g.pop();
	}

	private void go() {
		Emote e = at(pick);
		if (e == null) return;
		Game.I.show(null);
		Modules.EMOTES.play(e);
	}

	@Override
	public boolean onClick(double x, double y, int button) {
		double cx = canvasX(x), cy = canvasY(y), dx = cx - C, dy = cy - C, far = dx * dx + dy * dy;
		if (button != 0 || pages() > 1 && cx >= SIZE - 52 && cy >= SIZE - 24) {
			turn(1);
			return true;
		}
		if (mine.isEmpty()) {
			if (Math.abs(dx) < 92 && Math.abs(dy) < 31) Game.I.show(EpicMenu.emotes());
			return true;
		}
		if (far < 20 * 20 || far > (OUT + 30) * (OUT + 30)) return true;
		pick(slice(dx, dy));
		go();
		return true;
	}

	@Override
	public boolean onScroll(double x, double y, double amount) {
		if (amount != 0) turn(amount > 0 ? -1 : 1);
		return true;
	}

	@Override
	public boolean onKey(Key.Press p) {
		if (p.code == Key.Press.ENTER || p.code == 'E') go();
		else if (p.code >= '1' && p.code <= '8') {
			pick(p.code - '1');
			go();
		} else if (p.code == 'W' || p.code == 'S') pick(vertical(p.code == 'W'));
		else if (p.code == 'A' || p.code == Key.Press.LEFT) pick(pick < 0 ? last : Math.floorMod(pick - 1, N));
		else if (p.code == 'D' || p.code == Key.Press.RIGHT) pick(pick < 0 ? last : (pick + 1) % N);
		else if (Modules.EMOTES.keys.get(0).matches(p)) Game.I.show(null);
		else return false;
		return true;
	}

	/** The next one up or down on the side of the wheel where the picked one is. */
	private int vertical(boolean up) {
		int i = pick < 0 ? up ? 0 : N / 2 : pick, end = up ? 0 : N / 2;
		if (pick < 0 || i == end) return i;
		return i < N / 2 == up ? i - 1 : (i + 1) % N;
	}

	/** Escape plays the picked emote. */
	@Override
	public void onClose() {
		if (at(pick) != null) go();
		else Game.I.show(null);
	}
}
