package com.epicstudios.epiclauncher.client.ui;

import com.epicstudios.epiclauncher.Gfx;
import com.epicstudios.epiclauncher.Theme;
import com.epicstudios.epiclauncher.client.FastVideo;
import com.epicstudios.epiclauncher.client.Friends;
import com.epicstudios.epiclauncher.client.Game;
import com.epicstudios.epiclauncher.client.Page;
import com.epicstudios.epiclauncher.client.Style;
import java.util.ArrayList;
import java.util.List;

/**
 * The light main menu: one still picture, two big buttons and a row of small ones. It is drawn over
 * Minecraft's own title screen, which still does the work, so other mods keep finding that screen.
 */
public final class TitlePage extends Page {
	private static final String COPYRIGHT = "Copyright Mojang AB. Do not distribute!";

	private static final class Item {
		final String label, icon;
		final Runnable run;
		final boolean on;
		int x0, y0, x1, y1;

		Item(String label, String icon, boolean on, Runnable run) {
			this.label = label;
			this.icon = icon;
			this.on = on;
			this.run = run;
		}

		void at(int x, int y, int w, int h) {
			x0 = x;
			y0 = y;
			x1 = x + w;
			y1 = y + h;
		}

		boolean has(double x, double y) {
			return x >= x0 && x < x1 && y >= y0 && y < y1;
		}
	}

	private final List<Item> big = new ArrayList<Item>(), half = new ArrayList<Item>(), small = new ArrayList<Item>();
	private Item account, credits, friends;
	/** The offer to use faster video settings. */
	private final Item later = new Item("No thanks", "x", true, FastVideo::answer);
	private Item faster;

	public TitlePage() {
		super("Epic Client");
		FastVideo.look();
		if (Friends.available()) friends = new Item("Friends", "users", true, () -> Game.I.show(new FriendsPage(Game.I.screen())));
	}

	public void big(String label, String icon, boolean on, Runnable run) {
		big.add(new Item(label, icon, on, run));
	}

	/** Two of these share a line. */
	public void half(String label, String icon, Runnable run) {
		half.add(new Item(label, icon, true, run));
	}

	/** A square button in the bottom row; the label shows when the mouse is over it. */
	public void small(String label, String icon, boolean on, Runnable run) {
		small.add(new Item(label, icon, on, run));
	}

	public void account(String name, Runnable run) {
		account = new Item(name, "user", true, run);
	}

	public void credits(Runnable run) {
		credits = new Item(COPYRIGHT, null, true, run);
	}

	private int top() {
		return Math.max(24, (height - (friends == null ? 190 : 214)) / 2 - 6);
	}

	private void place(Gfx g) {
		int w = Math.min(204, width - 20), x = (width - w) / 2, y = top() + 72;
		for (Item i : big) {
			i.at(x, y, w, 20);
			y += 24;
		}
		for (int i = 0; i < half.size(); i++) half.get(i).at(x + i % 2 * (w / 2 + 2), y + i / 2 * 24, w / 2 - 2, 20);
		y += (half.size() + 1) / 2 * 24;
		if (friends != null) {
			friends.at(x, y, w, 20);
			y += 24;
		}
		y += 8;
		int n = small.size(), step = Math.min(24, (width - 12) / Math.max(1, n));
		for (int i = 0; i < n; i++) small.get(i).at(width / 2 - n * step / 2 + i * step + 2, y, 20, 20);
		if (account != null) account.at(6, 6, 26 + g.textWidth(g.fit(account.label, 110)), 18);
		int c = g.textWidth(COPYRIGHT);
		later.at(width - 24, 6, 18, 18);
		String button = FastVideo.slow() == null ? null : FastVideo.button();
		if (button == null) faster = null;
		else {
			if (faster == null || !faster.label.equals(button)) faster = new Item(button, "rocket", true, FastVideo::accept);
			int f = g.textWidth(button) + 23;
			faster.at(later.x0 - f - 3, 6, f, 18);
		}
		if (credits != null) credits.at(width - c - 4, height - 12, c + 4, 12);
	}

	private void button(Gfx g, Item i) {
		boolean hover = i.on && i.has(mouseX, mouseY);
		g.round(i.x0, i.y0, i.x1, i.y1, hover ? Theme.alpha(Style.accent(), 0xB8) : 0x8C0F1115);
		g.roundLine(i.x0, i.y0, i.x1, i.y1, hover ? 0x90FFFFFF : 0x2EFFFFFF);
	}

	@Override
	public void paintForeground(Gfx g) {
		place(g);
		// the picture is twice as wide as it is high and always fills the window
		int w = Math.max(width, height * 2), h = w / 2;
		g.image("textures/title.png", (width - w) / 2, (height - h) / 2, w, h);
		g.gradient(0, 0, width, height, 0x30000000, 0xA00B0D12);
		g.accentBar(0, 0, width, 1);

		int y = top();
		g.image("textures/logo.png", width / 2 - 20, y, 40, 40);
		String a = "EPIC", b = " CLIENT";
		float s = 2;
		g.push(width / 2f - g.textWidth(a + b) * s / 2, y + 46, s);
		g.text(a, 0, 0, 0xFFFFFFFF, true);
		g.text(b, g.textWidth(a), 0, Style.accent(), true);
		g.pop();

		for (Item i : big) label(g, i);
		for (Item i : half) label(g, i);
		if (friends != null) {
			label(g, friends);
			int n = Friends.waiting();
			if (n > 0) {
				int w2 = g.textWidth(String.valueOf(n)) + 8;
				g.round(friends.x1 - w2 - 5, friends.y0 + 4, friends.x1 - 5, friends.y0 + 16, Style.accent());
				g.text(String.valueOf(n), friends.x1 - w2 - 1, friends.y0 + 6, 0xFFFFFFFF, false);
			}
		}
		Item over = null;
		for (Item i : small) {
			button(g, i);
			g.icon(i.icon, i.x0 + 5, i.y0 + 5, 10, i.on ? 0xFFFFFFFF : 0xFF6B7280);
			if (i.has(mouseX, mouseY)) over = i;
		}
		if (over != null) g.centeredText(over.label, (over.x0 + over.x1) / 2, over.y1 + 5, 0xFFFFFFFF);
		if (account != null) {
			button(g, account);
			g.icon(account.icon, account.x0 + 5, account.y0 + 4, 10, Style.accent());
			g.text(g.fit(account.label, 110), account.x0 + 19, account.y0 + 5, 0xFFFFFFFF, false);
		}
		if (FastVideo.slow() != null) offer(g);
		Friends.popups(g, width);
		g.text("Minecraft " + Game.I.version(), 4, height - 10, 0xFF9AA1AD, false);
		if (credits != null) g.text(COPYRIGHT, credits.x0 + 2, height - 10, credits.has(mouseX, mouseY) ? 0xFFFFFFFF : 0xFF9AA1AD, false);
	}

	private void offer(Gfx g) {
		String why = FastVideo.slow();
		int end = faster == null ? later.x0 : faster.x0, x = end - g.textWidth(why) - 12;
		if (account != null && x < account.x1 + 4) { // a small window has only room for the buttons
			why = faster == null ? g.fit(why, end - 16 - account.x1) : "";
			x = faster == null ? end - g.textWidth(why) - 12 : end - 3;
		}
		g.round(x, 3, width - 3, 27, 0xC00F1115);
		g.roundLine(x, 3, width - 3, 27, Theme.alpha(Style.accent(), 0xA0));
		g.text(why, x + 7, 11, 0xFFFFFFFF, false);
		if (faster != null) {
			button(g, faster);
			g.icon(faster.icon, faster.x0 + 5, faster.y0 + 4, 10, Style.accent());
			g.text(faster.label, faster.x0 + 18, faster.y0 + 5, 0xFFFFFFFF, false);
		}
		button(g, later);
		g.icon(later.icon, later.x0 + 4, later.y0 + 4, 10, 0xFFFFFFFF);
	}

	private void label(Gfx g, Item i) {
		button(g, i);
		int color = i.on ? 0xFFFFFFFF : 0xFF6B7280, w = g.textWidth(i.label) + 15, x = (i.x0 + i.x1 - w) / 2;
		g.icon(i.icon, x, i.y0 + 5, 10, color);
		g.text(i.label, x + 15, i.y0 + 6, color, false);
	}

	@Override
	public boolean onClick(double x, double y, int button) {
		if (button != 0) return true;
		List<Item> all = new ArrayList<Item>(big);
		all.addAll(half);
		all.addAll(small);
		if (friends != null) all.add(friends);
		if (account != null) all.add(account);
		if (credits != null) all.add(credits);
		if (FastVideo.slow() != null) {
			if (faster != null) all.add(faster);
			all.add(later);
		}
		for (Item i : all) {
			if (!i.on || !i.has(x, y)) continue;
			Game.I.sound("click");
			i.run.run();
			break;
		}
		return true;
	}

	@Override
	public void onClose() {}
}
