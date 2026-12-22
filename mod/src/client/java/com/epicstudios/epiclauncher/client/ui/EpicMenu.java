package com.epicstudios.epiclauncher.client.ui;

import com.epicstudios.epiclauncher.Gfx;
import com.epicstudios.epiclauncher.Theme;
import com.epicstudios.epiclauncher.client.ClientConfig;
import com.epicstudios.epiclauncher.client.EpicClient;
import com.epicstudios.epiclauncher.client.HudModule;
import com.epicstudios.epiclauncher.client.Module;
import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.Setting;
import com.epicstudios.epiclauncher.client.Style;
import com.epicstudios.epiclauncher.client.rewind.RewindListScreen;
import com.epicstudios.epiclauncher.platform.Platform;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.Screen;

/** The Epic Client menu (Right Shift): every mod with its switch and settings, plus the look of the client. */
public class EpicMenu extends Canvas {
	private static final int W = 480, H = 290, SIDE = 108, TOP = 34, BOTTOM = 26;
	private static final int CARD_W = 116, CARD_H = 44, GAP = 6, X0 = SIDE + 9;

	private final Screen parent;
	private static Module.Category category; // null = all
	private static boolean appearance;
	private Module open;
	private String search = "";
	private float scroll, scrollTo;
	private int contentH;
	private final Map<Object, Float> anim = new IdentityHashMap<>();
	private Setting.Num dragging;
	private Setting.Color picking;
	private int pickPart; // 1 = shade square, 2 = hue, 3 = opacity
	private float hue, sat, val;
	private KeyMapping binding;
	private final List<Hit> hits = new ArrayList<>();

	private record Hit(int x0, int y0, int x1, int y1, boolean clipped, Click run) {}

	private interface Click {
		void run(int button);
	}

	public EpicMenu(Screen parent) {
		super("Epic Client", W, H);
		this.parent = parent;
	}

	public EpicMenu(Screen parent, Module open) {
		this(parent);
		this.open = open;
	}

	private void hit(int x0, int y0, int x1, int y1, Click run) {
		hits.add(new Hit(x0, y0, x1, y1, false, run));
	}

	/** A click area inside the scrolling part; clicks outside the visible part are ignored. */
	private void hitIn(int x0, int y0, int x1, int y1, Click run) {
		hits.add(new Hit(x0, y0, x1, y1, true, run));
	}

	private boolean inView() {
		return my >= TOP && my < H - BOTTOM;
	}

	private float ease(Object key, boolean on) {
		float v = anim.getOrDefault(key, on ? 1f : 0f), t = on ? 1 : 0;
		v = Style.ANIMATIONS.on() ? v + (t - v) * Math.min(1, dt * 16) : t;
		if (Math.abs(v - t) < 0.01f) v = t;
		anim.put(key, v);
		return v;
	}

	@Override
	protected void paint(Gfx g) {
		hits.clear();
		scroll += (scrollTo - scroll) * (Style.ANIMATIONS.on() ? Math.min(1, dt * 18) : 1);
		g.round(-1, -1, W + 1, H + 1, Theme.alpha(Style.accent(), 0x50));
		g.round(0, 0, W, H, Style.bg());
		g.fill(SIDE, 0, SIDE + 1, H, 0x30FFFFFF);
		for (int i = 0; i < 40; i++) {
			float t = i / 39f;
			int c = t < 0.5f ? Theme.mix(Style.accent(), Style.accent2(), t * 2) : Theme.mix(Style.accent2(), Style.accent3(), t * 2 - 1);
			g.fill(2 + (W - 4) * i / 40, 0, 2 + (W - 4) * (i + 1) / 40, 2, c);
		}
		sidebar(g);
		if (open != null) modulePage(g);
		else if (appearance) appearancePage(g);
		else grid(g);
		if (contentH > H - TOP - BOTTOM) {
			int view = H - TOP - BOTTOM, bar = Math.max(16, view * view / contentH);
			int y = TOP + Math.round((view - bar) * scroll / Math.max(1, contentH - view));
			g.fill(W - 5, y, W - 3, y + bar, 0x60FFFFFF);
		}
		scrollTo = Math.max(0, Math.min(scrollTo, contentH - (H - TOP - BOTTOM)));
	}

	private void sidebar(Gfx g) {
		logo(g, 10, 10);
		int y = 40;
		y = tab(g, y, "All mods", category == null && !appearance, () -> { category = null; appearance = false; });
		for (Module.Category c : Module.Category.values()) {
			y = tab(g, y, c.label, category == c && !appearance, () -> { category = c; appearance = false; });
		}
		y += 5;
		g.fill(12, y - 2, SIDE - 12, y - 1, 0x25FFFFFF);
		y += 3;
		tab(g, y, "Appearance", appearance, () -> appearance = true);

		if (button(g, "Edit HUD", 10, H - 48, SIDE - 20, 17, true)) tooltip = "Move and resize everything on your HUD";
		hit(10, H - 48, SIDE - 10, H - 31, b -> Platform.setScreen(new HudEditor(this)));
		button(g, "Epic Rewind", 10, H - 27, SIDE - 20, 17, false);
		hit(10, H - 27, SIDE - 10, H - 10, b -> Platform.setScreen(new RewindListScreen(this)));
	}

	private int tab(Gfx g, int y, String label, boolean on, Runnable run) {
		boolean hover = over(8, y, SIDE - 8, y + 17);
		if (on) {
			g.round(8, y, SIDE - 8, y + 17, Theme.alpha(Style.accent(), 0x38));
			g.fill(8, y + 3, 10, y + 14, Style.accent());
		} else if (hover) g.round(8, y, SIDE - 8, y + 17, 0x14FFFFFF);
		g.text(label, 16, y + 5, on ? 0xFFFFFFFF : hover ? Theme.TEXT : Theme.MUTED, false);
		hit(8, y, SIDE - 8, y + 17, b -> {
			run.run();
			open = null;
			picking = null;
			binding = null;
			scroll = scrollTo = 0;
		});
		return y + 19;
	}

	private List<Module> shown() {
		String q = search.toLowerCase(Locale.ROOT).trim();
		List<Module> l = new ArrayList<>();
		for (Module m : Modules.ALL) {
			if (!q.isEmpty() ? m.name.toLowerCase(Locale.ROOT).contains(q) || m.description.toLowerCase(Locale.ROOT).contains(q) : category == null || m.category == category) l.add(m);
		}
		return l;
	}

	private void grid(Gfx g) {
		int sx = X0, sw = 176;
		g.round(sx, 9, sx + sw, 26, Style.card());
		g.roundLine(sx, 9, sx + sw, 26, search.isEmpty() ? Theme.LINE : Style.accent());
		boolean caret = System.currentTimeMillis() / 500 % 2 == 0;
		g.text(search.isEmpty() ? "Type to search mods..." : g.fit(search, sw - 16) + (caret ? "_" : ""), sx + 6, 14, search.isEmpty() ? 0xFF6B7280 : Theme.TEXT, false);
		List<Module> list = shown();
		long on = Modules.ALL.stream().filter(Module::enabled).count();
		String count = on + " of " + Modules.ALL.size() + " on";
		g.text(count, W - 12 - g.textWidth(count), 14, Theme.MUTED, false);

		int rows = (list.size() + 2) / 3;
		contentH = rows * (CARD_H + GAP) + 4;
		Module hovered = null;
		g.clip(SIDE + 1, TOP, W, H - BOTTOM);
		int off = Math.round(scroll);
		for (int i = 0; i < list.size(); i++) {
			Module m = list.get(i);
			int x = X0 + i % 3 * (CARD_W + GAP), y = TOP + 2 + i / 3 * (CARD_H + GAP) - off;
			if (y > H - BOTTOM || y + CARD_H < TOP) continue;
			boolean hover = inView() && over(x, y, x + CARD_W, y + CARD_H);
			if (hover) hovered = m;
			float t = ease(m, m.enabled());
			g.round(x, y, x + CARD_W, y + CARD_H, hover ? Style.cardHover() : Style.card());
			g.roundLine(x, y, x + CARD_W, y + CARD_H, Theme.mix(0xFF2C313A, Style.accent(), Math.max(t * 0.85f, hover ? 0.4f : 0)));
			g.item(m.icon(), x + 7, y + 7);
			toggle(g, x + CARD_W - 27, y + 7, t);
			boolean gear = !m.settings.isEmpty() || !m.keys.isEmpty();
			if (gear) {
				boolean gh = inView() && over(x + CARD_W - 46, y + 5, x + CARD_W - 30, y + 20);
				dots(g, x + CARD_W - 42, y + 11, gh ? Style.accent() : Theme.MUTED);
			}
			g.text(g.fit(m.name, CARD_W - 12), x + 7, y + 30, m.enabled() ? 0xFFFFFFFF : Theme.MUTED, false);
			if (gear) hitIn(x + CARD_W - 46, y + 3, x + CARD_W - 29, y + 21, b -> openModule(m));
			hitIn(x, y, x + CARD_W, y + CARD_H, b -> {
				if (b == 1 && gear) openModule(m);
				else {
					m.setEnabled(!m.enabled());
					ClientConfig.changed();
				}
			});
		}
		if (list.isEmpty()) g.centeredText("No mod matches \"" + search + "\"", (SIDE + W) / 2, 120, Theme.MUTED);
		g.endClip();
		String help = hovered != null ? hovered.description : "Click to turn on or off. Right-click for settings.";
		g.text(g.fit(help, W - SIDE - 24), X0, H - 16, hovered != null ? Theme.TEXT : Theme.MUTED, false);
	}

	private static void dots(Gfx g, int x, int y, int c) {
		for (int i = 0; i < 3; i++) g.fill(x + i * 4, y, x + i * 4 + 2, y + 2, c);
	}

	private void openModule(Module m) {
		open = m;
		picking = null;
		binding = null;
		scroll = scrollTo = 0;
	}

	private void modulePage(Gfx g) {
		Module m = open;
		button(g, "<", X0, 9, 17, 17, false);
		hit(X0, 9, X0 + 17, 26, b -> { open = null; picking = null; binding = null; scroll = scrollTo = 0; });
		g.item(m.icon(), X0 + 23, 9);
		g.text(m.name, X0 + 44, 14, 0xFFFFFFFF, false);
		toggle(g, W - 32, 12, ease(m, m.enabled()));
		hit(W - 34, 10, W - 10, 25, b -> { m.setEnabled(!m.enabled()); ClientConfig.changed(); });

		g.clip(SIDE + 1, TOP, W, H - BOTTOM);
		int y = TOP + 2 - Math.round(scroll), start = y;
		for (KeyMapping k : m.keys) y = keyRow(g, k, y);
		y = settings(g, m.settings, y);
		if (m instanceof HudModule h) {
			y = actionRow(g, y, "Position", "Move on screen", () -> Platform.setScreen(new HudEditor(this)));
			y = actionRow(g, y, "Put it back where it started", "Reset position", () -> { h.resetPosition(); ClientConfig.changed(); });
		}
		y = actionRow(g, y, "All options of this mod", "Reset", () -> { m.reset(); picking = null; ClientConfig.changed(); });
		contentH = y - start + 4;
		g.endClip();
		g.text(g.fit(m.description, W - SIDE - 24), X0, H - 16, Theme.MUTED, false);
	}

	private void appearancePage(Gfx g) {
		g.text("Appearance", X0, 14, 0xFFFFFFFF, false);
		g.clip(SIDE + 1, TOP, W, H - BOTTOM);
		int y = TOP + 2 - Math.round(scroll), start = y;
		int cell = (W - 12 - X0 - 7 * 4) / 8;
		for (int i = 0; i < Style.PRESETS.length; i++) {
			Style.Preset p = Style.PRESETS[i];
			int x = X0 + i * (cell + 4), idx = i;
			g.round(x, y, x + cell, y + 38, Style.card());
			g.roundLine(x, y, x + cell, y + 38, Style.THEME.is(i) ? 0xFFFFFFFF : Theme.LINE);
			int[] c = i == 7 ? new int[] {0xFFEF4444, 0xFF22C55E, 0xFF3B82F6} : new int[] {p.a(), p.b(), p.c()};
			for (int j = 0; j < 3; j++) g.fill(x + 6 + j * (cell - 12) / 3, y + 6, x + 6 + (j + 1) * (cell - 12) / 3, y + 20, c[j]);
			String n = g.fit(p.name(), cell - 2);
			g.text(n, x + (cell - g.textWidth(n)) / 2, y + 26, Theme.MUTED, false);
			hitIn(x, y, x + cell, y + 38, b -> { Style.THEME.set(idx); ClientConfig.changed(); });
		}
		y += 44;
		y = keyRow(g, EpicClient.MENU_KEY, y);
		List<Setting<?>> rest = new ArrayList<>(List.of(Style.SETTINGS));
		rest.remove(Style.THEME);
		y = settings(g, rest, y);
		y = actionRow(g, y, "Every mod and colour", "Reset everything", () -> {
			for (Module m : Modules.ALL) m.reset();
			for (Setting<?> s : Style.SETTINGS) s.reset();
			ClientConfig.changed();
		});
		contentH = y - start + 4;
		g.endClip();
		g.text("Colours apply to this menu and to the HUD mods that use the accent.", X0, H - 16, Theme.MUTED, false);
	}

	private int rowBack(Gfx g, int y, int h, String label) {
		int x1 = W - 12;
		g.round(X0, y, x1, y + h, inView() && over(X0, y, x1, y + 20) ? Style.cardHover() : Style.card());
		g.text(label, X0 + 7, y + 7, Theme.TEXT, false);
		return x1;
	}

	private int keyRow(Gfx g, KeyMapping k, int y) {
		String label = net.minecraft.network.chat.Component.translatable(k.getName()).getString();
		int x1 = rowBack(g, y, 21, label);
		boolean on = binding == k;
		String v = on ? "Press a key" : k.isUnbound() ? "Not set" : k.getTranslatedKeyMessage().getString();
		button(g, v, x1 - 96, y + 3, 92, 15, on);
		hitIn(x1 - 96, y + 3, x1 - 4, y + 18, b -> binding = on ? null : k);
		return y + 24;
	}

	private int actionRow(Gfx g, int y, String label, String button, Runnable run) {
		int x1 = rowBack(g, y, 21, label);
		button(g, button, x1 - 96, y + 3, 92, 15, false);
		hitIn(x1 - 96, y + 3, x1 - 4, y + 18, b -> run.run());
		return y + 24;
	}

	private int settings(Gfx g, List<Setting<?>> list, int y) {
		for (Setting<?> s : list) {
			if (!s.visible()) continue;
			if (s instanceof Setting.Bool b) {
				int x1 = rowBack(g, y, 21, s.name);
				toggle(g, x1 - 26, y + 5, ease(s, b.on()));
				hitIn(X0, y, x1, y + 21, k -> { b.set(!b.on()); ClientConfig.changed(); });
			} else if (s instanceof Setting.Num n) {
				int x1 = rowBack(g, y, 21, s.name), bx = x1 - 146, bw = 90;
				float f = (float) ((n.get() - n.min) / (n.max - n.min));
				g.round(bx, y + 8, bx + bw, y + 13, 0xFF3A404C);
				g.fill(bx, y + 9, bx + Math.round(bw * f), y + 12, Style.accent());
				int kx = bx + Math.round((bw - 5) * f);
				g.fill(kx, y + 6, kx + 5, y + 15, 0xFFFFFFFF);
				String l = n.label();
				g.text(l, x1 - 5 - g.textWidth(l), y + 7, Theme.MUTED, false);
				if (dragging == n) slide(n, bx, bw);
				hitIn(bx - 4, y, bx + bw + 4, y + 21, k -> { dragging = n; slide(n, bx, bw); });
			} else if (s instanceof Setting.Choice c) {
				int x1 = rowBack(g, y, 21, s.name);
				button(g, c.label(), x1 - 116, y + 3, 112, 15, false);
				hitIn(x1 - 116, y + 3, x1 - 4, y + 18, k -> { c.cycle(k == 1 ? -1 : 1); ClientConfig.changed(); });
			} else if (s instanceof Setting.Action a) {
				y = actionRow(g, y, s.name, a.button, a.run) - 24;
			} else if (s instanceof Setting.Color c) {
				boolean on = picking == c;
				int x1 = rowBack(g, y, on ? 88 : 21, s.name);
				checker(g, x1 - 34, y + 5, 28, 11);
				g.fill(x1 - 34, y + 5, x1 - 6, y + 16, c.get());
				hitIn(X0, y, x1, y + 21, k -> {
					picking = on ? null : c;
					if (picking != null) readHsv(c.get());
				});
				if (on) {
					picker(g, c, y + 24);
					y += 67;
				}
			}
			y += 24;
		}
		return y;
	}

	private void slide(Setting.Num n, int bx, int bw) {
		n.set(n.min + (n.max - n.min) * Math.max(0, Math.min(1, (mx - bx) / bw)));
		ClientConfig.changed();
	}

	private static void checker(Gfx g, int x, int y, int w, int h) {
		g.fill(x, y, x + w, y + h, 0xFF9CA3AF);
		for (int i = 0; i < w; i += 4) for (int j = 0; j < h; j += 4) if ((i + j) / 4 % 2 == 0) g.fill(x + i, y + j, Math.min(x + w, x + i + 4), Math.min(y + h, y + j + 4), 0xFFE5E7EB);
	}

	private void picker(Gfx g, Setting.Color c, int y) {
		int sx = X0 + 8, sw = 120, sh = 56, hx = sx + sw + 10, bw = 130;
		int pure = net.minecraft.util.Mth.hsvToRgb(Math.min(hue, 0.9999f), 1, 1) | 0xFF000000;
		for (int i = 0; i < 30; i++) {
			int top = Theme.mix(0xFFFFFFFF, pure, i / 29f);
			g.gradient(sx + i * 4, y, sx + i * 4 + 4, y + sh, top, 0xFF000000);
		}
		int px = sx + Math.round(sat * (sw - 1)), py = y + Math.round((1 - val) * (sh - 1));
		g.fill(px - 2, py - 2, px + 3, py + 3, 0xFF000000);
		g.fill(px - 1, py - 1, px + 2, py + 2, 0xFFFFFFFF);
		for (int i = 0; i < 26; i++) g.fill(hx + i * 5, y, hx + i * 5 + 5, y + 10, net.minecraft.util.Mth.hsvToRgb(i / 26f, 1, 1) | 0xFF000000);
		int hk = hx + Math.round(hue * (bw - 2));
		g.fill(hk - 1, y - 1, hk + 2, y + 11, 0xFFFFFFFF);
		checker(g, hx, y + 16, bw, 10);
		int rgb = c.get() & 0xFFFFFF;
		for (int i = 0; i < 26; i++) g.fill(hx + i * 5, y + 16, hx + i * 5 + 5, y + 26, Theme.alpha(rgb, i * 255 / 25));
		int ak = hx + Math.round((c.get() >>> 24) / 255f * (bw - 2));
		g.fill(ak - 1, y + 15, ak + 2, y + 27, 0xFFFFFFFF);
		int[] quick = {0xFFFFFF, 0x8B5CF6, 0xEC4899, 0xEF4444, 0xF59E0B, 0xFACC15, 0x22C55E, 0x06B6D4, 0x3B82F6, 0x111827};
		for (int i = 0; i < quick.length; i++) {
			int qx = hx + i * 13, q = quick[i];
			g.fill(qx, y + 33, qx + 10, y + 43, 0xFF000000 | q);
			hitIn(qx, y + 33, qx + 11, y + 44, b -> { c.set(c.get() & 0xFF000000 | q); readHsv(c.get()); ClientConfig.changed(); });
		}
		g.text(String.format("#%06X  %d%%", rgb, (c.get() >>> 24) * 100 / 255), hx, y + 48, Theme.MUTED, false);
		hitIn(sx, y, sx + sw, y + sh, b -> pickPart = 1);
		hitIn(hx, y - 2, hx + bw, y + 12, b -> pickPart = 2);
		hitIn(hx, y + 14, hx + bw, y + 28, b -> pickPart = 3);
		if (pickPart != 0) {
			int a = c.get() >>> 24;
			if (pickPart == 1) {
				sat = (float) Math.max(0, Math.min(1, (mx - sx) / sw));
				val = (float) Math.max(0, Math.min(1, 1 - (my - y) / sh));
			} else if (pickPart == 2) hue = (float) Math.max(0, Math.min(1, (mx - hx) / bw));
			else a = (int) Math.round(Math.max(0, Math.min(1, (mx - hx) / bw)) * 255);
			c.set(a << 24 | net.minecraft.util.Mth.hsvToRgb(Math.min(hue, 0.9999f), sat, val) & 0xFFFFFF);
			ClientConfig.changed();
		}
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

	@Override
	protected boolean onClick(double x, double y, int button) {
		if (binding != null) {
			if (button > 1) {
				bind(Platform.mouseKey(button));
				return true;
			}
			binding = null;
		}
		double cx = canvasX(x), cy = canvasY(y);
		boolean view = cy >= TOP && cy < H - BOTTOM;
		for (Hit h : List.copyOf(hits)) {
			if (h.clipped && !view) continue;
			if (cx >= h.x0 && cy >= h.y0 && cx < h.x1 && cy < h.y1) {
				click();
				h.run.run(button);
				return true;
			}
		}
		return false;
	}

	@Override
	protected boolean onRelease(double x, double y, int button) {
		dragging = null;
		pickPart = 0;
		return false;
	}

	@Override
	protected boolean onScroll(double x, double y, double amount) {
		scrollTo = (float) Math.max(0, Math.min(contentH - (H - TOP - BOTTOM), scrollTo - amount * 36));
		return true;
	}

	private void bind(InputConstants.Key k) {
		binding.setKey(k);
		KeyMapping.resetMapping();
		mc.options.save();
		binding = null;
	}

	@Override
	protected boolean onKey(int key, InputConstants.Key full) {
		if (binding != null) {
			bind(key == InputConstants.KEY_ESCAPE ? InputConstants.UNKNOWN : full);
			return true;
		}
		if (EpicClient.isMenuKey(full)) {
			onClose();
			return true;
		}
		if (key == InputConstants.KEY_ESCAPE && (open != null || !search.isEmpty())) {
			if (open != null) open = null;
			else search = "";
			scroll = scrollTo = 0;
			return true;
		}
		if (key == InputConstants.KEY_BACKSPACE && open == null && !search.isEmpty()) {
			search = search.substring(0, search.length() - 1);
			scroll = scrollTo = 0;
			return true;
		}
		return false;
	}

	@Override
	protected boolean onType(String text) {
		if (open != null || appearance || binding != null || search.length() > 30) return false;
		search += text;
		scroll = scrollTo = 0;
		return true;
	}

	@Override
	public void onClose() {
		ClientConfig.saveIfChanged();
		Platform.setScreen(parent);
	}
}
