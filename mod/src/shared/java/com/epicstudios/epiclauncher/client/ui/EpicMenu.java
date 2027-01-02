package com.epicstudios.epiclauncher.client.ui;

import com.epicstudios.epiclauncher.Gfx;
import com.epicstudios.epiclauncher.Theme;
import com.epicstudios.epiclauncher.client.ClientConfig;
import com.epicstudios.epiclauncher.client.EpicClient;
import com.epicstudios.epiclauncher.client.Epyc;
import com.epicstudios.epiclauncher.client.Friends;
import com.epicstudios.epiclauncher.client.Game;
import com.epicstudios.epiclauncher.client.HudModule;
import com.epicstudios.epiclauncher.client.Key;
import com.epicstudios.epiclauncher.client.Module;
import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.Setting;
import com.epicstudios.epiclauncher.client.Style;
import com.epicstudios.epiclauncher.client.mods.CapeArt;
import com.epicstudios.epiclauncher.client.mods.Emote;
import com.epicstudios.epiclauncher.client.mods.Emotes;
import com.epicstudios.epiclauncher.client.mods.EpicCapes;
import com.epicstudios.epiclauncher.client.mods.PetArt;
import com.epicstudios.epiclauncher.client.rewind.Rewind;
import com.epicstudios.epiclauncher.client.rewind.RewindListPage;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** All mods with their switches and settings, plus the look of the client. */
public class EpicMenu extends Canvas {
	private static final int W = 480, H = 290, HEAD = 30, TOP = 56, BOTTOM = 26, X0 = 12, X1 = W - 20;
	private static final int COLS = 4, GAP = 6, CARD_W = (X1 - X0 - GAP * (COLS - 1)) / COLS, CARD_H = 62;
	private static final int ALL = 0, NEW = 1, FAVORITES = 2;
	private static final String[] CHIPS = {"All", "New", "Favorites", "HUD", "Visual", "Utility", "Performance"};

	private final Object parent;
	private static int chip = ALL;
	private boolean appearance;
	private Module open;
	private String search = "";
	private final Map<Object, Float> anim = new IdentityHashMap<Object, Float>();
	private Setting.Num dragging;
	private Setting.Color picking;
	private Setting.Text typing;
	private int pickPart; // 1 = shade square, 2 = hue, 3 = opacity
	private float hue, sat, val;
	private Key binding;

	public EpicMenu(Object parent) {
		super("Epic Client", W, H);
		this.parent = parent;
	}

	public EpicMenu(Object parent, Module open) {
		this(parent);
		this.open = open;
	}

	private float ease(Object key, boolean on) {
		Float was = anim.get(key);
		float t = on ? 1 : 0, v = was == null ? t : was;
		v = Style.ANIMATIONS.on() ? v + (t - v) * Math.min(1, dt * 16) : t;
		if (Math.abs(v - t) < 0.01f) v = t;
		anim.put(key, v);
		return v;
	}

	private void go(Module m, boolean look) {
		open = m;
		appearance = look;
		picking = null;
		binding = null;
		typing = null;
		jumpTop();
	}

	private static boolean options(Module m) {
		if (m instanceof HudModule || !m.keys.isEmpty()) return true;
		for (Setting<?> s : m.settings) if (!(s instanceof Setting.Hidden)) return true;
		return false;
	}

	private static void flip(Module m) {
		m.setEnabled(!m.enabled());
		ClientConfig.changed();
	}

	@Override
	protected void paint(Gfx g) {
		clearHits();
		scrollArea(open != null || appearance ? HEAD + 28 : TOP, H - BOTTOM, W - 13);
		g.round(-1, -1, W + 1, H + 1, Theme.alpha(Style.accent(), 0x50));
		g.round(0, 0, W, H, Style.bg());
		header(g);
		if (Epyc.opening() >= 0) {
			crates(g);
			return;
		}
		if (open != null) modulePage(g);
		else if (appearance) appearancePage(g);
		else grid(g);
		scrollBar(g);
	}

	// ---- header ----

	private void header(Gfx g) {
		g.fill(1, HEAD - 1, W - 1, HEAD, 0x28FFFFFF);
		logo(g, X0, 6);
		int x = 84;
		x = tab(g, x, "blocks", "Mods", !appearance, () -> go(null, false));
		x = tab(g, x, "palette", "Appearance", appearance, () -> go(null, true));
		x = tab(g, x, "map-pinned", "Waypoints", false, () -> Game.I.show(new WaypointsPage(this)));
		if (Rewind.I != null) x = tab(g, x, "history", "Rewind", false, () -> Game.I.show(new RewindListPage(this)));
		if (Friends.available()) tab(g, x, "users", "Friends", false, () -> Game.I.show(new FriendsPage(this)));
		iconButton(g, "x", W - 25, 7, 16, 16, Theme.MUTED);
		hit(W - 25, 7, W - 9, 23, b -> onClose());
	}

	private int tab(Gfx g, int x, String icon, String label, boolean on, Runnable run) {
		int w = g.textWidth(label) + 26;
		boolean hover = over(x, 0, x + w, HEAD);
		int c = on ? 0xFFFFFFFF : hover ? Theme.TEXT : Theme.MUTED;
		g.icon(icon, x + 6, 10, 10, on ? Style.accent() : c);
		g.text(label, x + 20, 11, c, false);
		if (on) g.fill(x + 4, HEAD - 2, x + w - 3, HEAD, Style.accent());
		hit(x, 0, x + w, HEAD, b -> run.run());
		return x + w + 2;
	}

	// ---- all mods ----

	private List<Module> shown() {
		String q = search.toLowerCase(Locale.ROOT).trim();
		List<Module> l = new ArrayList<Module>();
		for (Module m : Modules.ALL) {
			boolean in = !q.isEmpty() ? m.name.toLowerCase(Locale.ROOT).contains(q) || m.description.toLowerCase(Locale.ROOT).contains(q)
				: chip == ALL || (chip == NEW ? m.fresh : chip == FAVORITES ? m.favorite : m.category.label.equals(CHIPS[chip]));
			if (in) l.add(m);
		}
		return l;
	}

	private void grid(Gfx g) {
		int x = X0;
		for (int i = 0; i < CHIPS.length; i++) {
			final int idx = i;
			int w = g.textWidth(CHIPS[i]) + 11;
			boolean on = chip == i && search.isEmpty(), hover = over(x, 36, x + w, 51);
			g.round(x, 36, x + w, 51, on ? Style.accent() : hover ? 0x30FFFFFF : 0x18FFFFFF);
			g.text(CHIPS[i], x + 6, 40, on ? 0xFFFFFFFF : hover ? Theme.TEXT : Theme.MUTED, false);
			hit(x, 36, x + w, 51, b -> {
				chip = idx;
				search = "";
				jumpTop();
			});
			x += w + 3;
		}
		int sx = x + 5;
		g.round(sx, 36, W - 13, 51, Style.card());
		g.roundLine(sx, 36, W - 13, 51, search.isEmpty() ? Theme.LINE : Style.accent());
		g.icon("search", sx + 5, 39, 9, Theme.MUTED);
		boolean caret = System.currentTimeMillis() / 500 % 2 == 0;
		String shownText = search;
		while (g.textWidth(shownText) > W - 13 - sx - 28) shownText = shownText.substring(1);
		g.text(search.isEmpty() ? "Search" : shownText + (caret ? "_" : ""), sx + 18, 40, search.isEmpty() ? 0xFF6B7280 : Theme.TEXT, false);

		List<Module> list = shown();
		contentH = (list.size() + COLS - 1) / COLS * (CARD_H + GAP) + 2;
		Module hovered = null;
		g.clip(0, viewTop, W, viewBottom);
		int off = Math.round(scroll);
		for (int i = 0; i < list.size(); i++) {
			Module m = list.get(i);
			int cx = X0 + i % COLS * (CARD_W + GAP), cy = TOP + 2 + i / COLS * (CARD_H + GAP) - off;
			if (cy > viewBottom || cy + CARD_H < viewTop) continue;
			if (card(g, m, cx, cy)) hovered = m;
		}
		if (list.isEmpty()) {
			g.centeredText(!search.isEmpty() ? "No mod matches \"" + search + "\"" : chip == FAVORITES ? "Click the heart on a mod to keep it here" : "Nothing here", W / 2, 130, Theme.MUTED);
		}
		g.endClip();
		footer(g, hovered == null ? null : hovered.description, true);
	}

	private void footer(Gfx g, String help, boolean count) {
		button(g, "Edit HUD layout", X0, H - 21, 92, 16, false);
		hit(X0, H - 21, X0 + 92, H - 5, b -> Game.I.show(new HudEditor(parent)));
		int right = W - 13;
		if (count && help == null) {
			int on = 0;
			for (Module m : Modules.ALL) if (m.enabled()) on++;
			String s = on + " of " + Modules.ALL.size() + " mods on";
			g.text(s, right - g.textWidth(s), H - 17, Theme.MUTED, false);
		} else if (help != null) g.text(g.fit(help, right - X0 - 100), X0 + 100, H - 17, Theme.TEXT, false);
	}

	private boolean card(Gfx g, final Module m, int x, int y) {
		boolean hover = inView() && over(x, y, x + CARD_W, y + CARD_H);
		float t = ease(m, m.enabled());
		g.round(x, y, x + CARD_W, y + CARD_H, hover ? Style.cardHover() : Style.card());
		g.text(g.fit(m.name, CARD_W - 24), x + 6, y + 6, m.enabled() ? 0xFFFFFFFF : Theme.TEXT, false);
		g.icon(m.icon, x + CARD_W / 2 - 8, y + 21, 16, Theme.mix(0xFFB4BAC5, 0xFFFFFFFF, t));
		// bottom bar: settings and the switch
		final boolean gear = options(m);
		int by = y + CARD_H - 16, split = gear ? 20 : 0;
		boolean overBar = inView() && over(x, by, x + CARD_W, y + CARD_H);
		int c = Theme.mix(0xFF343A46, Theme.mix(Style.accent(), 0xFF000000, 0.12f), t);
		g.round(x, by - 2, x + CARD_W, y + CARD_H, overBar ? Theme.mix(c, 0xFFFFFFFF, 0.12f) : c);
		g.fill(x, by - 2, x + CARD_W, by, hover ? Style.cardHover() | 0xFF000000 : Style.card() | 0xFF000000);
		if (gear) {
			boolean gh = inView() && over(x, by, x + 20, y + CARD_H);
			g.icon("settings", x + 6, by + 3, 9, gh ? 0xFFFFFFFF : 0xFFD5D8DE);
			g.fill(x + 20, by + 2, x + 21, y + CARD_H - 2, 0x40000000);
		}
		String state = m.enabled() ? "Enabled" : "Disabled";
		g.text(state, x + split + (CARD_W - split - g.textWidth(state)) / 2, by + 4, m.enabled() ? 0xFFFFFFFF : Theme.MUTED, false);
		boolean hh = inView() && over(x + CARD_W - 17, y + 2, x + CARD_W, y + 17);
		g.icon(m.favorite ? "heart-full" : "heart", x + CARD_W - 14, y + 5, 9, m.favorite ? Theme.PINK : hh ? 0xFFFFFFFF : 0xFF7B8290);

		hitIn(x, y, x + CARD_W, y + CARD_H, b -> {
			if (b == 1 && gear) go(m, false);
			else flip(m);
		});
		if (gear) hitIn(x, by - 1, x + 21, y + CARD_H, b -> go(m, false));
		hitIn(x + CARD_W - 17, y, x + CARD_W, y + 17, b -> {
			m.favorite = !m.favorite;
			ClientConfig.changed();
		});
		return hover;
	}

	// ---- settings ----

	private void modulePage(Gfx g) {
		final Module m = open;
		iconButton(g, "arrow-left", X0 - 2, HEAD + 6, 16, 16, Theme.TEXT);
		hit(X0 - 2, HEAD + 6, X0 + 14, HEAD + 22, b -> go(null, false));
		g.icon(m.icon, X0 + 20, HEAD + 8, 12, Style.accent());
		g.text(m.name, X0 + 38, HEAD + 11, 0xFFFFFFFF, false);
		toggle(g, W - 34, HEAD + 9, ease(m, m.enabled()));
		String state = m.enabled() ? "On" : "Off";
		g.text(state, W - 39 - g.textWidth(state), HEAD + 11, Theme.MUTED, false);
		hit(W - 60, HEAD + 6, W - 12, HEAD + 23, b -> flip(m));

		g.clip(0, viewTop, W, viewBottom);
		int y = viewTop + 2 - Math.round(scroll), start = y;
		String now = m.status();
		if (now != null) {
			String[] lines = now.split("\n");
			int h = 10 + 11 * lines.length;
			g.round(X0, y, X1, y + h, Style.card());
			g.fill(X0, y + 2, X0 + 2, y + h - 2, Style.accent());
			for (int i = 0; i < lines.length; i++) g.text(g.fit(lines[i], X1 - X0 - 14), X0 + 8, y + 6 + 11 * i, i == 0 ? Theme.TEXT : Theme.MUTED, false);
			y += h + 3;
		}
		for (Key k : m.keys) y = keyRow(g, k, y);
		if (m == Modules.CAPES) y = shop(g, y);
		if (m == Modules.EMOTES || m == Modules.PETS) {
			Epyc.look();
			String note = Epyc.note();
			g.text(g.fit(note == null ? HINTS[m == Modules.PETS ? 2 : 1] : note, X1 - X0 - 14), X0 + 7, y + 3, note == null ? Theme.MUTED : Epyc.bad() ? 0xFFFCA5A5 : Theme.GREEN, false);
			y = m == Modules.PETS ? pets(g, y + 16) : emotes(g, y + 16);
		}
		y = settings(g, m.settings, y);
		if (m instanceof HudModule) {
			y = actionRow(g, y, "Position", "Move on screen", () -> Game.I.show(new HudEditor(parent)));
			y = actionRow(g, y, "Put it back where it started", "Reset position", () -> {
				((HudModule) m).resetPosition();
				ClientConfig.changed();
			});
		}
		if (options(m)) y = actionRow(g, y, "All options of this mod", "Reset", () -> {
			m.reset();
			picking = null;
			ClientConfig.changed();
		});
		contentH = y - start + 4;
		g.endClip();
		footer(g, m.keys.isEmpty() ? m.description : "Right-click a key to remove it.", false);
	}

	private void appearancePage(Gfx g) {
		g.text("Appearance", X0, HEAD + 11, 0xFFFFFFFF, false);
		g.clip(0, viewTop, W, viewBottom);
		int y = viewTop + 2 - Math.round(scroll), start = y;
		int cell = (X1 - X0 - 7 * 5) / 8;
		for (int i = 0; i < Style.PRESETS.length; i++) {
			Style.Preset p = Style.PRESETS[i];
			final int x = X0 + i * (cell + 5), idx = i;
			g.round(x, y, x + cell, y + 38, Style.card());
			g.roundLine(x, y, x + cell, y + 38, Style.THEME.is(i) ? 0xFFFFFFFF : Theme.LINE);
			int[] c = i == 7 ? new int[] {0xFFEF4444, 0xFF22C55E, 0xFF3B82F6} : new int[] {p.a, p.b, p.c};
			for (int j = 0; j < 3; j++) g.fill(x + 6 + j * (cell - 12) / 3, y + 6, x + 6 + (j + 1) * (cell - 12) / 3, y + 20, c[j]);
			String n = g.fit(p.name, cell - 2);
			g.text(n, x + (cell - g.textWidth(n)) / 2, y + 26, Theme.MUTED, false);
			hitIn(x, y, x + cell, y + 38, b -> {
				Style.THEME.set(idx);
				ClientConfig.changed();
			});
		}
		y += 44;
		y = keyRow(g, EpicClient.MENU_KEY, y);
		if (Friends.available()) y = keyRow(g, Friends.key(), y);
		List<Setting<?>> rest = new ArrayList<Setting<?>>(Arrays.asList(Style.SETTINGS));
		rest.remove(Style.THEME);
		y = settings(g, rest, y);
		final boolean sure = System.currentTimeMillis() - resetAsked < 4000;
		y = actionRow(g, y, sure ? "This can't be undone" : "Every mod and color", sure ? "Click again" : "Reset everything", () -> {
			if (!sure) {
				resetAsked = System.currentTimeMillis();
				return;
			}
			resetAsked = 0;
			for (Module m : Modules.ALL) m.reset();
			for (Setting<?> s : Style.SETTINGS) s.reset();
			ClientConfig.changed();
		});
		contentH = y - start + 4;
		g.endClip();
		footer(g, EpicClient.MENU_KEY.unset() ? "No menu key is set. Epic Client is still in Minecraft's main menu." : "Right-click a key to remove it.", false);
	}

	private void rowBack(Gfx g, int y, int h, String label) {
		g.round(X0, y, X1, y + h, inView() && over(X0, y, X1, y + 20) ? Style.cardHover() : Style.card());
		g.text(label, X0 + 7, y + 7, Theme.TEXT, false);
	}

	/** When "Reset everything" was clicked the first time; it asks for a second click. */
	private long resetAsked;

	private int keyRow(Gfx g, final Key k, int y) {
		rowBack(g, y, 21, k.title());
		final boolean on = binding == k;
		button(g, on ? "Press a key" : k.unset() ? "None" : k.label(), X1 - 96, y + 3, 92, 15, on);
		hitIn(X1 - 96, y + 3, X1 - 4, y + 18, b -> {
			if (b == 1) { // right click: no key
				binding = k;
				bind(null);
			} else binding = on ? null : k;
		});
		return y + 24;
	}

	private int actionRow(Gfx g, int y, String label, String button, Runnable run) {
		rowBack(g, y, 21, label);
		button(g, button, X1 - 96, y + 3, 92, 15, false);
		hitIn(X1 - 96, y + 3, X1 - 4, y + 18, b -> run.run());
		return y + 24;
	}

	private int settings(Gfx g, List<Setting<?>> list, int y) {
		for (Setting<?> s : list) {
			if (!s.visible()) continue;
			if (s instanceof Setting.Action) {
				Setting.Action a = (Setting.Action) s;
				y = actionRow(g, y, s.name, a.button, a.run);
				continue;
			}
			boolean pick = picking == s;
			boolean moving = s instanceof Setting.Color && ((Setting.Color) s).rgb() != Setting.Color.OFF;
			rowBack(g, y, !pick ? 21 : moving ? 109 : 88, s.name);
			if (s instanceof Setting.Bool) {
				final Setting.Bool v = (Setting.Bool) s;
				toggle(g, X1 - 26, y + 5, ease(s, v.on()));
				hitIn(X0, y, X1, y + 21, k -> {
					v.set(!v.on());
					ClientConfig.changed();
				});
			} else if (s instanceof Setting.Num) {
				slider(g, (Setting.Num) s, y);
			} else if (s instanceof Setting.Choice) {
				final Setting.Choice c = (Setting.Choice) s;
				button(g, c.label(), X1 - 116, y + 3, 112, 15, false);
				hitIn(X1 - 116, y + 3, X1 - 4, y + 18, k -> {
					c.cycle(k == 1 ? -1 : 1);
					ClientConfig.changed();
				});
			} else if (s instanceof Setting.Text) {
				final Setting.Text t = (Setting.Text) s;
				boolean on = typing == t;
				g.round(X1 - 204, y + 3, X1 - 4, y + 18, 0xFF12141A);
				g.roundLine(X1 - 204, y + 3, X1 - 4, y + 18, on ? Style.accent() : Theme.LINE);
				String v = t.get();
				while (g.textWidth(v) > 184) v = v.substring(1);
				g.text(on ? v + (System.currentTimeMillis() / 500 % 2 == 0 ? "_" : "") : v.isEmpty() ? "Click to type" : v, X1 - 198, y + 7, on || !v.isEmpty() ? Theme.TEXT : 0xFF6B7280, false);
				hitIn(X1 - 204, y + 3, X1 - 4, y + 18, k -> typing = t);
			} else if (s instanceof Setting.Color) {
				final Setting.Color c = (Setting.Color) s;
				checker(g, X1 - 34, y + 5, 28, 11);
				g.fill(X1 - 34, y + 5, X1 - 6, y + 16, c.get());
				hitIn(X0, y, X1, y + 21, k -> {
					picking = pick ? null : c;
					if (picking != null) readHsv(c.picked());
				});
				button(g, "RGB", X1 - 72, y + 3, 34, 15, moving);
				hitIn(X1 - 72, y + 3, X1 - 38, y + 18, k -> {
					c.rgb(moving ? Setting.Color.OFF : Setting.Color.WAVE);
					picking = c;
					readHsv(c.picked());
					ClientConfig.changed();
				});
				if (pick) {
					picker(g, c, y + 24);
					y += 67;
					if (moving) {
						rgbRow(g, c, y + 21);
						y += 21;
					}
				}
			}
			y += 24;
		}
		return y;
	}

	/** The balance, and below it one of the shelves. */
	private int shop(Gfx g, int y) {
		Epyc.look();
		final int daily = Epyc.daily();
		String have = Epyc.known() ? "You have " + Epyc.balance() + " Epyc" : "Epyc: waiting for Epic Studios";
		if (daily > 0) y = actionRow(g, y, have, "Get " + daily + " for today", Epyc::takeDaily);
		else {
			rowBack(g, y, 21, have);
			y += 24;
		}
		if (Epyc.note() != null) {
			String note = Epyc.note();
			// a long one, as after three crates, goes over two lines
			String one = g.fit(note, X1 - X0 - 14);
			int cut = one.length() < note.length() ? note.lastIndexOf(' ', Math.max(1, one.length() - 4)) : -1;
			g.text(cut < 0 ? one : note.substring(0, cut), X0 + 7, y + 3, Epyc.bad() ? 0xFFFCA5A5 : Theme.GREEN, false);
			if (cut >= 0) g.text(g.fit(note.substring(cut + 1), X1 - X0 - 14), X0 + 7, y + 13, Epyc.bad() ? 0xFFFCA5A5 : Theme.GREEN, false);
			y += cut < 0 ? 16 : 26;
		} else {
			// always a line here, so that "Click again" doesn't move the button away
			g.text(g.fit(HINTS[shelf], X1 - X0 - 14), X0 + 7, y + 3, Theme.MUTED, false);
			y += 16;
		}
		int left = Epyc.crates("daily") + Epyc.crates("friday"), wide = (X1 - X0 + 3) / SHELVES.length;
		for (int i = 0; i < SHELVES.length; i++) {
			final int to = i;
			int x = X0 + i * wide;
			button(g, i == 3 && left > 0 ? SHELVES[i] + " (" + left + ")" : SHELVES[i], x, y, wide - 3, 16, shelf == i);
			hitIn(x, y, x + wide - 3, y + 16, b -> {
				shelf = to;
				asked = null;
			});
		}
		y += 20;
		if (shelf == 0) return capes(g, y);
		if (shelf == 1) return emotes(g, y);
		if (shelf == 2) return pets(g, y);
		if (shelf == 3) return crateShelf(g, y);
		if (shelf == 4) return ranks(g, y);
		y = task(g, y, "discord", "Join the Epic Client Discord server");
		y = task(g, y, "sarhad", "Download Sarhad Siege");
		if (Epyc.task("discord") + Epyc.task("sarhad") > 0) return y;
		rowBack(g, y, 21, "You have done all tasks. Come back every day for your reward and your crate.");
		return y + 24;
	}

	/** The parts of the Epic Capes page. The capes come first, so that changing one needs no scrolling. */
	private static final String[] SHELVES = {"Capes", "Emotes", "Pets", "Crates", "Ranks", "Tasks"};
	private static final String[] HINTS = {"Red is Legendary, blue is Rare, green is Common.", "Click your emotes to choose up to 8 for the wheel (B). Click a number to take it off.", "Click one of your pets to take it with you. Click it again to turn it off.", "Click a crate to open it or to see its chances.",
			"Your best rank counts, whichever one you show.", "Every task pays once."};
	private static int shelf;

	/** The Cosmetics page with the emotes, for the wheel of somebody who has none. */
	static EpicMenu emotes() {
		shelf = 1;
		return new EpicMenu(null, Modules.CAPES);
	}

	/** What each rank brings, how to get it, and which one others see. */
	private int ranks(Gfx g, int y) {
		int[] at = {X0 + 144, X0 + 222, X0 + 298, X0 + 374}, colors = {Theme.MUTED, 0xFFFFB52E, 0xFFFF5C5C, 0xFFA3FF12};
		String[][] rows = {{"What ranks bring", "No rank", "Elite", "Media", "Epyc"}, {"Daily reward", "10 Epyc", "20 Epyc", "25 Epyc", "30 Epyc"}, {"Daily Crates", "1", "2", "2", "3"},
			{"Open all at once", "-", "Yes", "Yes", "Yes"}, {"Name in the game", "Plain", "Gold", "Red", "Lime, glows"}, {"Place in the Tab list", "After ranks", "After Media", "After Epyc", "After Mod"},
			{"How to get it", "", "Crates", "Videos", "Crates"}};
		g.round(X0, y, X1, y + 7 + rows.length * 12, Style.card());
		for (int r = 0; r < rows.length; r++) {
			g.text(rows[r][0], X0 + 7, y + 5 + r * 12, r == 0 ? Theme.TEXT : Theme.MUTED, false);
			for (int c = 0; c < at.length; c++) g.text(rows[r][c + 1], at[c], y + 5 + r * 12, colors[c], false);
		}
		y += 10 + rows.length * 12;
		y = actionRow(g, y, "Media: promote Epic Client. Short 5,000+ or video 250+ views", "Open Discord", Epyc::media);
		JsonObject ranks = Epyc.ranks();
		JsonArray mine = ranks == null ? new JsonArray() : ranks.getAsJsonArray("mine");
		for (JsonElement r : mine) if (r.getAsJsonObject().get("id").getAsString().equals("mod")) {
			rowBack(g, y, 21, "Mod: 5x daily reward, 5 Daily Crates, 2 Friday Crates, everything half price");
			y += 24;
		}
		if (mine.size() < 2) return y;
		int shown = 0;
		for (int i = 0; i < mine.size(); i++) if (mine.get(i).getAsJsonObject().get("id").equals(ranks.get("shown"))) shown = i;
		final JsonObject next = mine.get((shown + 1) % mine.size()).getAsJsonObject();
		return actionRow(g, y, "Others see your " + mine.get(shown).getAsJsonObject().get("name").getAsString() + " rank", "Show " + next.get("name").getAsString(), () -> Epyc.show(next.get("id").getAsString()));
	}

	private static final String[] KINDS = {"daily", "basic", "emote", "pet", "friday"}, KIND_NAMES = {"Daily Crate", "Basic Crate", "Emote Skin Crate", "Pet Crate", "Friday Crate"};
	private static final int[] KIND_COLORS = {0xFF7C4DFF, 0xFF2F8FFF, 0xFFFF3355, 0xFFFF8A1F, 0xFF12B886};
	/** The crate somebody clicked, which asks what to do, and the one whose chances show. Nothing at first. */
	private static String asked, chances;

	private static int kindColor(String kind) {
		for (int i = 0; i < KINDS.length; i++) if (KINDS[i].equals(kind)) return KIND_COLORS[i];
		return KIND_COLORS[0];
	}

	private static void crateArt(Gfx g, String kind, int x, int y, int size, int alpha) {
		g.icon("crate-" + kind + "-body", x, y, size, Theme.alpha(0xFFFFFF, alpha));
		g.icon("crate-" + kind + "-lid", x, y, size, Theme.alpha(0xFFFFFF, alpha));
	}

	/** What a crate costs, or 0 for a free one. */
	private static int cost(JsonObject crate) { return crate.has("price") ? crate.get("price").getAsInt() : 0; }

	private int crateShelf(Gfx g, int y) {
		if (asked != null && Epyc.crate(asked) != null) return ask(g, y, asked);
		int gap = 5, wide = (X1 - X0 + gap) / KINDS.length - gap, high = 124;
		for (int i = 0; i < KINDS.length; i++) {
			final String kind = KINDS[i];
			JsonObject crate = Epyc.crate(kind);
			if (crate == null) continue;
			int x = X0 + i * (wide + gap), left = Epyc.crates(kind), price = cost(crate), color = KIND_COLORS[i];
			boolean hover = inView() && over(x, y, x + wide, y + high), can = price > 0 || left > 0;
			float in = ease("crate" + kind, hover);
			g.round(x, y, x + wide, y + high, Style.card() | 0xFF000000);
			g.gradient(x + 1, y + 2, x + wide - 1, y + 84, Theme.alpha(color, 0x58 + (int) (0x38 * in)), Theme.alpha(color, 0));
			g.roundLine(x, y, x + wide, y + high, hover ? color : Theme.LINE);
			int size = 72 + Math.round(6 * in);
			crateArt(g, kind, x + (wide - size) / 2, y + 3 - Math.round(4 * in), size, can ? 255 : 110);
			if (left > 1) {
				g.round(x + wide - 22, y + 4, x + wide - 4, y + 17, color);
				g.text("x" + left, x + wide - 13 - g.textWidth("x" + left) / 2, y + 7, 0xFFFFFFFF, false);
			}
			whole(g, KIND_NAMES[i], x, wide, y + 74, 0xFFFFFFFF);
			middle(g, price > 0 ? price + " Epyc" : left > 0 ? "Free" : kind.equals("friday") ? "Back on Friday" : "Back tomorrow", x, wide, y + 86, price > 0 ? 0xFFFFD23F : left > 0 ? Theme.GREEN : Theme.MUTED);
			button(g, can ? "Open Crate" : "See chances", x + 6, y + 102, wide - 12, 16, can);
			hitIn(x, y, x + wide, y + high, b -> {
				if (can) asked = kind;
				else chances = kind.equals(chances) ? null : kind;
			});
		}
		y += high + 5;
		return chances == null || Epyc.crate(chances) == null ? y : chances(g, y, chances);
	}

	private static void middle(Gfx g, String s, int x, int wide, int y, int argb) {
		s = g.fit(s, wide - 4);
		g.text(s, x + (wide - g.textWidth(s)) / 2, y, argb, false);
	}

	/** Like middle, but a name that is too long gets smaller letters. */
	private static void whole(Gfx g, String s, int x, int wide, int y, int argb) {
		float w = g.textWidth(s), small = Math.min(1, (wide - 4) / w);
		if (small == 1) {
			middle(g, s, x, wide, y, argb);
			return;
		}
		g.push(x + Math.round((wide - w * small) / 2), y + 1, small);
		g.text(s, 0, 0, argb, false);
		g.pop();
	}

	/** What to do with the clicked crate: see the chances, or open it. */
	private int ask(Gfx g, int y, final String kind) {
		JsonObject crate = Epyc.crate(kind);
		final int left = Epyc.crates(kind), price = cost(crate), color = kindColor(kind), high = 128;
		g.round(X0, y, X1, y + high, Style.card() | 0xFF000000);
		g.gradient(X0 + 1, y + 2, X1 - 1, y + high - 2, Theme.alpha(color, 0x50), Theme.alpha(color, 0x08));
		g.roundLine(X0, y, X1, y + high, color);
		crateArt(g, kind, X0 + 14, y + 2 + (int) Math.round(2 * Math.sin(System.currentTimeMillis() / 400.0)), 122, 255);
		int x = X0 + 152, wide = X1 - 12 - x;
		iconButton(g, "x", X1 - 20, y + 4, 16, 16, Theme.MUTED);
		for (int i = 0; i < KINDS.length; i++) if (KINDS[i].equals(kind)) {
			g.push(x, y + 14, 1.5f);
			g.text(KIND_NAMES[i], 0, 0, 0xFFFFFFFF, true);
			g.pop();
		}
		String about = kind.equals("pet") ? "One pet: Legendary, Rare or Common." : kind.equals("emote") ? "One emote: Legendary, Rare or Common." : kind.equals("basic") ? "A cape, Epyc or a rank. Open as many as you like." : kind.equals("friday") ? "The best prizes. A new one comes every Friday." : left > 1 ? "You have " + left + " of them today." : "A free prize, every day.";
		g.text(g.fit(about, wide), x, y + 33, Theme.MUTED, false);
		boolean show = kind.equals(chances);
		button(g, show ? "Hide chances" : "See chances", x, y + 54, wide, 20, false);
		hitIn(x, y + 54, x + wide, y + 74, b -> chances = show ? null : kind);
		boolean two = price == 0 && left > 1;
		int first = two ? wide * 2 / 3 : wide;
		if (price > 0 || left > 0) {
			button(g, price > 0 ? "Open for " + price + " Epyc" : two ? "Open all " + left : "Open", x, y + 80, first, 24, true);
			hitIn(x, y + 80, x + first, y + 104, b -> {
				if (price > 0) Epyc.buyCrate(kind);
				else Epyc.openCrates(kind, left);
			});
			if (two) {
				button(g, "Open one", x + first + 4, y + 80, wide - first - 4, 24, false);
				hitIn(x + first + 4, y + 80, x + wide, y + 104, b -> Epyc.openCrates(kind, 1));
			}
		} else middle(g, kind.equals("friday") ? "The next one comes on Friday" : "The next one comes tomorrow", x, wide, y + 88, Theme.MUTED);
		hitIn(X1 - 20, y + 4, X1 - 4, y + 20, b -> asked = null);
		y += high + 5;
		return show ? chances(g, y, kind) : y;
	}

	/** Everything that can be in this crate and how likely it is. */
	private int chances(Gfx g, int y, String kind) {
		JsonArray prizes = Epyc.crate(kind).getAsJsonArray("prizes");
		int n = prizes.size(), cols = 7, cell = (X1 - X0 + 3) / cols, high = 69;
		for (int i = 0; i < n; i++) {
			JsonObject p = prizes.get(i).getAsJsonObject();
			int x = X0 + i % cols * cell, mid = x + (cell - 3) / 2, top = y + i / cols * high;
			if (top + high < viewTop || top > viewBottom) continue;
			prize(g, p, x, top, cell - 3, high - 3, 1);
			double chance = p.get("chance").getAsDouble();
			String odds = (chance == Math.rint(chance) ? String.valueOf((int) chance) : String.valueOf(chance)) + "%";
			g.text(odds, mid - g.textWidth(odds) / 2, top + 56, Theme.MUTED, false);
		}
		return y + (n + cols - 1) / cols * high;
	}

	/** When the player wanted a ninth emote on the wheel. */
	private long wheelFull;

	/** Every emote, to buy or to put on the wheel. */
	private int emotes(Gfx g, int y) {
		final List<Emote> wheel = Modules.EMOTES.wheel();
		boolean full = System.currentTimeMillis() - wheelFull < 4000 && wheel.size() == Emotes.WHEEL;
		rowBack(g, y, 21, full ? "Your wheel is full. Take one off first." : "On your wheel: " + wheel.size() + " of " + Emotes.WHEEL);
		if (full) g.roundLine(X0, y, X1, y + 21, 0xFFFCA5A5);
		y += 24;
		final int cols = 7, cell = (X1 - X0 + 3) / cols, high = 78;
		for (int i = 0; i < Emotes.ALL.length; i++) {
			final Emote e = Emotes.ALL[i];
			int x = X0 + i % cols * cell, top = y + i / cols * high, wide = cell - 3;
			if (top + high < viewTop || top > viewBottom) continue;
			final int price = Epyc.emote(e.id), place = wheel.indexOf(e);
			boolean hover = inView() && over(x, top, x + wide, top + high - 3);
			g.round(x, top, x + wide, top + high - 3, Style.card() | 0xFF000000);
			g.gradient(x + 1, top + 2, x + wide - 1, top + 50, Theme.alpha(e.color(), hover ? 0x90 : 0x58), Theme.alpha(e.color(), 0x08));
			g.roundLine(x, top, x + wide, top + high - 3, Theme.alpha(e.color(), hover || place >= 0 ? 0xFF : 0x80));
			Figure.draw(g, e, System.currentTimeMillis() % 1_000_000 / 1000.0 + i, x + wide / 2, top + 47, e.id.equals("sword") ? 0.75 : tall(e) ? 0.95 : 1.15, 1);
			g.layer();
			middle(g, e.name, x, wide, top + 52, 0xFFFFFFFF);
			if (place >= 0) {
				g.round(x + 3, top + 3, x + 16, top + 16, e.color());
				g.text(String.valueOf(place + 1), x + 7, top + 6, 0xFF0B0C10, false);
			}
			middle(g, place >= 0 ? "On wheel" : price == 0 ? "Yours" : Epyc.sure("emote:" + e.id) ? "Buy?" : price + " Epyc", x, wide, top + 63, price == 0 ? Theme.GREEN : 0xFFFFD23F);
			hitIn(x, top, x + wide, top + high - 3, b -> {
				if (price > 0) Epyc.buy("emote:" + e.id, null, price);
				else if (!Modules.EMOTES.choose(e)) wheelFull = System.currentTimeMillis();
			});
		}
		return y + (Emotes.ALL.length + cols - 1) / cols * high;
	}

	/** Every pet, to buy, to take along or to turn off. */
	private int pets(Gfx g, int y) {
		if (open == Modules.CAPES) { // the page of the mod says it above
			rowBack(g, y, 21, Modules.PETS.status());
			y += 24;
		}
		final int cols = 7, cell = (X1 - X0 + 3) / cols, high = 78;
		for (int i = 0; i < PetArt.ALL.length; i++) {
			final PetArt p = PetArt.ALL[i];
			int x = X0 + i % cols * cell, top = y + i / cols * high, wide = cell - 3;
			if (top + high < viewTop || top > viewBottom) continue;
			final int price = Epyc.pet(p);
			final boolean with = Modules.PETS.mine() == p;
			boolean hover = inView() && over(x, top, x + wide, top + high - 3);
			g.round(x, top, x + wide, top + high - 3, Style.card() | 0xFF000000);
			g.gradient(x + 1, top + 2, x + wide - 1, top + 50, Theme.alpha(p.color(), hover || with ? 0x90 : 0x58), Theme.alpha(p.color(), 0x08));
			g.roundLine(x, top, x + wide, top + high - 3, Theme.alpha(p.color(), hover || with ? 0xFF : 0x80));
			int size = 46 + Math.round(4 * ease(p, hover));
			g.icon("pet-" + p.id, x + (wide - size) / 2, top + 50 - size, size, 0xFFFFFFFF);
			whole(g, p.name, x, wide, top + 52, 0xFFFFFFFF);
			middle(g, with ? hover ? "Turn off" : "With you" : price == 0 ? hover ? "Take along" : "Yours" : Epyc.sure("pet:" + p.id) ? "Buy?" : price + " Epyc", x, wide, top + 63, price == 0 ? Theme.GREEN : 0xFFFFD23F);
			hitIn(x, top, x + wide, top + high - 3, b -> {
				if (price > 0) Epyc.buy("pet:" + p.id, null, price);
				else Modules.PETS.take(with ? null : p);
			});
		}
		return y + (PetArt.ALL.length + cols - 1) / cols * high;
	}

	/** Emotes that need room above the head. */
	private static boolean tall(Emote e) { return e.id.equals("sword") || e.id.equals("flip") || e.id.equals("power") || e.id.equals("orb"); }

	private static CapeArt cape(String id) {
		for (CapeArt c : EpicCapes.ALL) if (c.id.equals(id)) return c;
		return null;
	}

	private static int prizeColor(JsonObject p) {
		Emote e = p.has("emote") ? Emotes.find(p.get("emote").getAsString()) : null;
		if (e != null) return e.color();
		PetArt pet = p.has("pet") ? PetArt.find(p.get("pet").getAsString()) : null;
		if (pet != null) return pet.color();
		CapeArt c = p.has("cape") ? cape(p.get("cape").getAsString()) : null;
		if (c != null) return c.color();
		return p.has("nothing") ? 0xFF8B8799 : p.has("double") ? 0xFF2EE6C5 : p.has("rank") ? p.get("rank").getAsString().equals("epyc") ? 0xFFA3FF12 : 0xFFFFB52E : p.has("cape") ? 0xFFC084FC : 0xFFFF8A1F;
	}

	/** A box with a prize of the crate: its picture and its name. */
	private void prize(Gfx g, JsonObject p, int x, int y, int wide, int high, float light) {
		int mid = x + wide / 2, w = 25, h = 40;
		g.round(x, y, x + wide, y + high, Theme.mix(0xFF0E0C16, Style.card() | 0xFF000000, light));
		Emote emote = p.has("emote") ? Emotes.find(p.get("emote").getAsString()) : null;
		if (emote != null) {
			g.gradient(x + 1, y + 2, x + wide - 1, y + h + 4, Theme.alpha(emote.color(), (int) (0x70 * light)), Theme.alpha(emote.color(), 0));
			Figure.draw(g, emote, System.currentTimeMillis() % 1_000_000 / 1000.0, mid, y + h, emote.id.equals("sword") ? 0.66 : tall(emote) ? 0.8 : 1, Math.max(0.4f, light));
			middle(g, emote.name, x, wide, y + h + 6, emote.color());
			return;
		}
		PetArt pet = p.has("pet") ? PetArt.find(p.get("pet").getAsString()) : null;
		if (pet != null) {
			g.gradient(x + 1, y + 2, x + wide - 1, y + h + 4, Theme.alpha(pet.color(), (int) (0x70 * light)), Theme.alpha(pet.color(), 0));
			g.icon("pet-" + pet.id, mid - 21, y + 2, 42, Theme.mix(0xFF404040, 0xFFFFFFFF, light));
			whole(g, pet.name, x, wide, y + h + 6, pet.color());
			return;
		}
		String rank = !p.has("rank") ? null : p.get("rank").getAsString().equals("epyc") ? "Epyc" : "Elite";
		CapeArt cape = p.has("cape") ? cape(p.get("cape").getAsString()) : null;
		if (cape != null) g.gradient(x + 1, y + 2, x + wide - 1, y + h + 4, Theme.alpha(cape.color(), (int) (0x70 * light)), Theme.alpha(cape.color(), 0));
		Object picture = cape == null ? null : Modules.CAPES.preview(cape);
		if (picture != null) g.cape(picture, mid - w / 2, y + 3, w, h);
		else g.icon(p.has("nothing") ? "x" : rank != null || p.has("double") ? "sparkles" : "package", mid - 8, y + 15, 16, p.has("epyc") ? Style.accent() : prizeColor(p));
		String name = g.fit(rank != null ? rank + " rank" : cape != null ? cape.name : p.has("epyc") ? p.get("epyc").getAsInt() + " Epyc" : p.has("double") ? "Daily x2" : p.has("nothing") ? "Nothing" : "Cape", wide - 2);
		g.text(name, mid - g.textWidth(name) / 2, y + h + 6, rank == null && cape == null ? Theme.TEXT : prizeColor(p), false);
	}

	private int heard;

	/** Crates that open: they shake, the lid flies off, light comes out, and the prizes spin until they stop. */
	private void crates(Gfx g) {
		long t = Epyc.opening();
		final JsonObject crate = Epyc.crate(Epyc.kind());
		if (t < 0 || crate == null) return;
		JsonArray prizes = crate.getAsJsonArray("prizes");
		int n = Math.max(1, Epyc.reels()), mid = W / 2, top = HEAD, bottom = H - 1, cy = (top + H - 44) / 2;
		boolean done = t >= Epyc.OPEN + Epyc.SPIN;
		int color = kindColor(Epyc.kind());
		if (done) for (int i = 0; i < n; i++) {
			JsonObject p = prizes.get(Epyc.prize(i, Epyc.STOP, prizes)).getAsJsonObject();
			if (!p.has("epyc")) color = prizeColor(p);
		}
		g.clip(1, top, W - 1, bottom);
		g.fill(1, top, W - 1, bottom, 0xFF0B0912);
		int pop = Epyc.OPEN - 700; // when the lid comes off
		float lit = Math.max(0, Math.min(1, (t - pop) / 500f)), calm = Math.max(0, Math.min(1, (t - Epyc.OPEN + 150) / 300f));
		if (lit > 0) light(g, mid, cy, color, lit * (done ? 1 : 1 - 0.5f * calm), t);
		if (calm < 1) for (int i = 0; i < n; i++) {
			int x = mid + Math.round((i - (n - 1) / 2f) * 110);
			if (lit > 0) beam(g, x, cy, lit * (1 - calm));
			box(g, x, cy, t + 130 * i, pop + 130 * i, 1 - calm, Epyc.kind());
			sparks(g, x, cy - 6, color, t - pop);
		}
		if (t >= Epyc.OPEN) {
			int wide = 58, step = wide + 5, high = 58, y = cy - n * (high + 5) / 2;
			double at = Epyc.passed();
			int first = (int) Math.floor(at);
			for (int r = 0; r < n; r++, y += high + 5) {
				for (int k = first - 4; k <= first + 5; k++) {
					int x = (int) Math.round(mid - wide / 2.0 + (k - at) * step);
					if (x > W || x + wide < 0) continue;
					JsonObject p = prizes.get(Epyc.prize(r, k, prizes)).getAsJsonObject();
					boolean won = done && k == Epyc.STOP;
					if (won) for (int e = 5; e > 0; e--) g.round(x - e, y - e, x + wide + e, y + high + e, Theme.alpha(prizeColor(p), 0x26));
					prize(g, p, x, y, wide, high, won || !done ? 1 : 0.3f);
					if (won) g.roundLine(x - 1, y - 1, x + wide + 1, y + high + 1, prizeColor(p));
				}
			}
			if (!done) g.fill(mid, cy - n * (high + 5) / 2 - 3, mid + 1, cy + n * (high + 5) / 2, 0xFFFFFFFF);
			// a click for every prize that passes, once they are slow enough to hear them one by one
			int beat = (int) Math.floor(at + 0.5);
			if (beat != heard && t > Epyc.OPEN + Epyc.SPIN * 0.45) click();
			heard = beat;
		}
		if (done) sparks(g, mid, cy, color, t - Epyc.OPEN - Epyc.SPIN);
		String note = Epyc.note();
		if (done && note != null && !Epyc.bad()) {
			String one = g.fit(note, W - 40);
			int cut = one.length() < note.length() ? note.lastIndexOf(' ', Math.max(1, one.length() - 4)) : -1;
			g.centeredText(cut < 0 ? one : note.substring(0, cut), mid, H - (cut < 0 ? 38 : 44), 0xFFFFFFFF);
			if (cut >= 0) g.centeredText(g.fit(note.substring(cut + 1), W - 40), mid, H - 33, 0xFFFFFFFF);
		}
		g.endClip();
		button(g, done ? "Continue" : "Skip", mid - 40, H - 21, 80, 16, done);
		hit(mid - 40, H - 21, mid + 40, H - 5, b -> Epyc.skip());
	}

	/** Rays that turn slowly and a glow, made of small boxes because every Minecraft version can draw those. */
	private static void light(Gfx g, int cx, int cy, int color, float power, long t) {
		int rays = 14;
		for (int i = 0; i < rays; i++) {
			double a = i * Math.PI * 2 / rays + t / 5200.0, sx = Math.cos(a), sy = Math.sin(a);
			for (int d = 10; d < 270; d += 6) {
				int x = cx + (int) (sx * d), y = cy + (int) (sy * d), half = 2 + d / 14;
				int alpha = (int) (0x58 * power * (1 - d / 270f));
				if (alpha > 0) g.fill(x - half, y - half, x + half, y + half, Theme.alpha(color, alpha));
			}
		}
		for (int r = 78; r > 4; r -= 6) {
			int c = Theme.mix(0xFFFFFFFF, color, Math.min(1, r / 50f));
			// a circle of rows
			for (int y = -r; y < r; y += 4) {
				int half = (int) Math.sqrt(r * r - (y + 2) * (y + 2));
				g.fill(cx - half, cy + y, cx + half, cy + y + 4, Theme.alpha(c, (int) (0x1C * power)));
			}
		}
	}

	/** Light out of an open crate, wider at the top. */
	private static void beam(Gfx g, int cx, int cy, float power) {
		for (int half = 46; half > 6; half -= 8)
			for (int i = 0; i < 12; i++) {
				int wide = 14 + (half - 14) * i / 11 + 8, y = cy - i * 9;
				if (wide > 0) g.fill(cx - wide, y - 9, cx + wide, y, Theme.alpha(Theme.mix(0xFFFFF3D6, 0xFFFFB347, i / 11f), (int) (0x26 * power * (1 - i / 12f))));
			}
	}

	private static void sparks(Gfx g, int cx, int cy, int color, long t) {
		if (t < 0 || t > 1500) return;
		int[] colors = {0xFFFFFFFF, color, 0xFFFFD08A, 0xFFC4B5FD, 0xFFA3FF12};
		float s = t / 1500f, out = 1 - (1 - s) * (1 - s) * (1 - s);
		for (int i = 0; i < 70; i++) {
			double a = i * 2.39996, far = 60 + i * 73 % 150;
			int x = cx + (int) (Math.cos(a) * far * out), y = cy + (int) (Math.sin(a) * far * 0.75 * out + 50 * s * s), size = 1 + i % 3;
			g.fill(x, y, x + size + 1, y + size + 1, Theme.alpha(colors[i % colors.length], (int) (255 * (1 - s))));
		}
	}

	/** One crate. It shakes until `pop`, then its lid flies away. */
	private static void box(Gfx g, int cx, int cy, long t, int pop, float show, String kind) {
		int a = (int) (255 * show), size = 112;
		if (a < 8) return;
		double wild = Math.min(1, t / (double) pop);
		int x = cx - size / 2 + (t < pop ? (int) Math.round(Math.sin(t / 22.0) * 3 * wild) : 0), y = cy - size / 2 - (t < pop ? (int) Math.round(Math.abs(Math.sin(t / 90.0)) * 4 * wild) : 0);
		g.icon("crate-" + kind + "-body", x, y, size, Theme.alpha(0xFFFFFF, a));
		float fly = Math.max(0, Math.min(1, (t - pop) / 550f));
		a = (int) (a * (1 - fly));
		if (a >= 8) g.icon("crate-" + kind + "-lid", x + Math.round(fly * 24), y - Math.round((1 - (1 - fly) * (1 - fly)) * 60), size, Theme.alpha(0xFFFFFF, a));
	}

	private int task(Gfx g, int y, final String id, String label) {
		int epyc = Epyc.task(id);
		return epyc == 0 ? y : actionRow(g, y, label, "Get " + epyc + " Epyc", () -> Epyc.start(id));
	}

	/** Every Epic Cape to pick from. */
	private int capes(Gfx g, int y) {
		final int cols = 7, cell = (X1 - X0) / cols, w = 35, h = 56, high = h + 19;
		for (int i = 0; i <= EpicCapes.ALL.length; i++) {
			final CapeArt c = i == 0 ? null : EpicCapes.BY_RARITY[i - 1];
			int x = X0 + i % cols * cell, top = y + i / cols * high;
			if (top + high < viewTop || top > viewBottom) continue;
			boolean on = Modules.CAPES.mine() == c, hover = inView() && over(x, top, x + cell - 3, top + high - 3);
			g.round(x, top, x + cell - 3, top + high - 3, hover ? Style.cardHover() : Style.card());
			if (c != null) {
				g.gradient(x + 1, top + 2, x + cell - 4, top + high - 5, Theme.alpha(c.color(), hover ? 0x80 : 0x50), Theme.alpha(c.color(), 0x08));
				g.roundLine(x, top, x + cell - 3, top + high - 3, Theme.alpha(c.color(), hover ? 0xFF : 0x80));
			}
			if (on) g.roundLine(x, top, x + cell - 3, top + high - 3, Style.accent());
			int cx = x + (cell - 3 - w) / 2;
			Object picture = c == null ? null : Modules.CAPES.preview(c);
			if (picture != null) g.cape(picture, cx, top + 3, w, h);
			else if (c == null) g.icon("x", cx + 9, top + 22, 16, Theme.MUTED);
			String name = g.fit(c == null ? "No cape" : c.name, cell - 5);
			g.text(name, x + (cell - 3 - g.textWidth(name)) / 2, top + h + 5, on ? 0xFFFFFFFF : Theme.TEXT, false);
			final boolean own = c == null || Epyc.owns(c.id);
			if (!own) {
				String price = Epyc.sure(c.id) ? "Buy?" : Epyc.price(c.id) + " Epyc";
				int pw = g.textWidth(price), px = x + (cell - 3 - pw) / 2;
				g.layer();
				g.round(px - 4, top + h - 12, px + pw + 4, top + h + 1, Epyc.sure(c.id) ? Style.accent() : 0xE60B0C10);
				g.text(price, px, top + h - 9, 0xFFFFFFFF, false);
			}
			hitIn(x, top, x + cell - 3, top + high - 3, b -> {
				if (own) Modules.CAPES.wear(c);
				else Epyc.buy(c.id, c, Epyc.price(c.id));
			});
		}
		return y + (EpicCapes.ALL.length + cols) / cols * high + 1;
	}

	private void slider(Gfx g, final Setting.Num n, int y) {
		final int bx = X1 - 186, bw = 120;
		float f = (float) ((n.get() - n.min) / (n.max - n.min));
		g.round(bx, y + 8, bx + bw, y + 13, 0xFF3A404C);
		g.fill(bx, y + 9, bx + Math.round(bw * f), y + 12, Style.accent());
		int kx = bx + Math.round((bw - 5) * f);
		g.fill(kx, y + 6, kx + 5, y + 15, 0xFFFFFFFF);
		String l = n.label();
		g.text(l, X1 - 5 - g.textWidth(l), y + 7, Theme.MUTED, false);
		if (dragging == n) slide(n, bx, bw);
		hitIn(bx - 4, y, bx + bw + 4, y + 21, k -> {
			dragging = n;
			slide(n, bx, bw);
		});
	}

	/** How the RGB colors move, under the color picker. */
	private void rgbRow(Gfx g, final Setting.Color c, int y) {
		if (c.waves) {
			button(g, c.rgb() == Setting.Color.WAVE ? "Wave" : "Fade", X0 + 8, y + 3, 120, 15, false);
			hitIn(X0 + 8, y + 3, X0 + 128, y + 18, b -> {
				c.rgb(c.rgb() == Setting.Color.WAVE ? Setting.Color.FADE : Setting.Color.WAVE);
				ClientConfig.changed();
			});
		}
		g.text("RGB speed", X1 - 194 - g.textWidth("RGB speed"), y + 7, Theme.TEXT, false);
		slider(g, c.speed, y);
	}

	private void slide(Setting.Num n, int bx, int bw) {
		n.set(n.min + (n.max - n.min) * Math.max(0, Math.min(1, (mx - bx) / bw)));
		ClientConfig.changed();
	}

	private static void checker(Gfx g, int x, int y, int w, int h) {
		g.fill(x, y, x + w, y + h, 0xFF9CA3AF);
		for (int i = 0; i < w; i += 4) for (int j = 0; j < h; j += 4) if ((i + j) / 4 % 2 == 0) g.fill(x + i, y + j, Math.min(x + w, x + i + 4), Math.min(y + h, y + j + 4), 0xFFE5E7EB);
	}

	private void picker(Gfx g, final Setting.Color c, int y) {
		int sx = X0 + 8, sw = 120, sh = 56, hx = sx + sw + 10, bw = 130;
		int pure = Style.rgb(hue, 1, 1);
		for (int i = 0; i < 30; i++) g.gradient(sx + i * 4, y, sx + i * 4 + 4, y + sh, Theme.mix(0xFFFFFFFF, pure, i / 29f), 0xFF000000);
		int px = sx + Math.round(sat * (sw - 1)), py = y + Math.round((1 - val) * (sh - 1));
		g.fill(px - 2, py - 2, px + 3, py + 3, 0xFF000000);
		g.fill(px - 1, py - 1, px + 2, py + 2, 0xFFFFFFFF);
		for (int i = 0; i < 26; i++) g.fill(hx + i * 5, y, hx + i * 5 + 5, y + 10, Style.rgb(i / 26f, 1, 1));
		int hk = hx + Math.round(hue * (bw - 2));
		g.fill(hk - 1, y - 1, hk + 2, y + 11, 0xFFFFFFFF);
		checker(g, hx, y + 16, bw, 10);
		int rgb = c.picked() & 0xFFFFFF;
		for (int i = 0; i < 26; i++) g.fill(hx + i * 5, y + 16, hx + i * 5 + 5, y + 26, Theme.alpha(rgb, i * 255 / 25));
		int ak = hx + Math.round((c.picked() >>> 24) / 255f * (bw - 2));
		g.fill(ak - 1, y + 15, ak + 2, y + 27, 0xFFFFFFFF);
		int[] quick = {0xFFFFFF, 0x8B5CF6, 0xEC4899, 0xEF4444, 0xF59E0B, 0xFACC15, 0x22C55E, 0x06B6D4, 0x3B82F6, 0x111827};
		for (int i = 0; i < quick.length; i++) {
			final int qx = hx + i * 13, q = quick[i];
			g.fill(qx, y + 33, qx + 10, y + 43, 0xFF000000 | q);
			hitIn(qx, y + 33, qx + 11, y + 44, b -> {
				c.set(c.picked() & 0xFF000000 | q);
				c.rgb(Setting.Color.OFF);
				readHsv(c.picked());
				ClientConfig.changed();
			});
		}
		g.text(String.format("#%06X  %d%%", rgb, (c.picked() >>> 24) * 100 / 255), hx, y + 48, Theme.MUTED, false);
		hitIn(sx, y, sx + sw, y + sh, b -> pickPart = 1);
		hitIn(hx, y - 2, hx + bw, y + 12, b -> pickPart = 2);
		hitIn(hx, y + 14, hx + bw, y + 28, b -> pickPart = 3);
		if (pickPart == 0) return;
		int a = c.picked() >>> 24;
		if (pickPart == 1) {
			sat = (float) Math.max(0, Math.min(1, (mx - sx) / sw));
			val = (float) Math.max(0, Math.min(1, 1 - (my - y) / sh));
		} else if (pickPart == 2) hue = (float) Math.max(0, Math.min(1, (mx - hx) / bw));
		else a = (int) Math.round(Math.max(0, Math.min(1, (mx - hx) / bw)) * 255);
		if (pickPart != 3) c.rgb(Setting.Color.OFF); // a picked color replaces RGB; the opacity counts for both
		c.set(a << 24 | Style.rgb(hue, sat, val) & 0xFFFFFF);
		ClientConfig.changed();
	}

	private void readHsv(int c) {
		float r = (c >> 16 & 255) / 255f, gr = (c >> 8 & 255) / 255f, b = (c & 255) / 255f;
		float max = Math.max(r, Math.max(gr, b)), min = Math.min(r, Math.min(gr, b)), d = max - min;
		val = max;
		sat = max == 0 ? 0 : d / max;
		if (d == 0) return;
		float h = max == r ? (gr - b) / d : max == gr ? 2 + (b - r) / d : 4 + (r - gr) / d;
		hue = (h / 6 + 1) % 1;
	}

	// ---- input ----

	@Override
	public boolean onClick(double x, double y, int button) {
		if (binding != null) {
			if (button > 1) {
				bind(Game.I.mouse(button));
				return true;
			}
			binding = null;
		}
		typing = null;
		return clickAt(canvasX(x), canvasY(y), button);
	}

	@Override
	public boolean onRelease(double x, double y, int button) {
		dragging = null;
		pickPart = 0;
		return super.onRelease(x, y, button);
	}

	private void bind(Key.Press p) {
		binding.bind(p);
		Game.I.saveOptions();
		binding = null;
	}

	@Override
	public boolean onKey(Key.Press p) {
		if (binding != null) {
			bind(p.code == Key.Press.ESCAPE ? null : p);
			return true;
		}
		if (typing != null) {
			String t = typing.get();
			if (p.code == Key.Press.BACKSPACE && !t.isEmpty()) typing.set(t.substring(0, t.offsetByCodePoints(t.length(), -1)));
			else if (p.code == Key.Press.ENTER || p.code == Key.Press.ESCAPE) typing = null;
			ClientConfig.changed();
			return true;
		}
		if (EpicClient.MENU_KEY.matches(p)) {
			onClose();
			return true;
		}
		if (p.code == Key.Press.ESCAPE && (open != null || appearance || !search.isEmpty())) {
			if (open == null && !appearance) search = "";
			go(null, false);
			return true;
		}
		if (p.code == Key.Press.BACKSPACE && open == null && !search.isEmpty()) {
			search = search.substring(0, search.length() - 1);
			jumpTop();
			return true;
		}
		return false;
	}

	@Override
	public boolean onType(String text) {
		if (typing != null) {
			if (typing.get().length() < 100) typing.set(typing.get() + text);
			ClientConfig.changed();
			return true;
		}
		if (open != null || appearance || binding != null || search.length() > 30) return false;
		search += text;
		jumpTop();
		return true;
	}

	@Override
	public void onClose() {
		ClientConfig.saveIfChanged();
		Game.I.show(parent);
	}
}
