package com.epicstudios.epiclauncher.client.mods;

import com.epicstudios.epiclauncher.Gfx;
import com.epicstudios.epiclauncher.Theme;
import com.epicstudios.epiclauncher.client.Game;
import com.epicstudios.epiclauncher.client.HudModule;
import com.epicstudios.epiclauncher.client.Key;
import com.epicstudios.epiclauncher.client.Module;
import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.Setting;
import com.epicstudios.epiclauncher.client.Stats;
import com.epicstudios.epiclauncher.client.Style;
import com.epicstudios.epiclauncher.client.TextHud;
import com.epicstudios.epiclauncher.client.rewind.Seen;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** The HUD boxes Epic Client started with. More of them are in MoreHud. */
public final class HudMods {
	private static final PotionEffects EFFECTS = new PotionEffects();

	private HudMods() {}

	/** True while our effect list replaces Minecraft's own icons. */
	public static boolean hidesVanillaEffects() {
		return EFFECTS.enabled() && EFFECTS.hideVanilla.on();
	}

	public static void addAll(List<Module> out) {
		out.add(new TextHud.Line("fps", "FPS", "Shows your frames per second.", "gauge", true, "~FPS", 0, 0, 4, 4, 4, "144",
			() -> Seen.unknown() ? "" : String.valueOf(Game.I.fps())));
		out.add(new TextHud.Line("ping", "Ping", "Shows your delay to the server.", "wifi", true, "~ms", 0, 0, 58, 4, 10, "24", () -> {
			if (Seen.unknown()) return "";
			int p = Game.I.ping();
			return p < 0 ? "-" : String.valueOf(p);
		}));
		out.add(new Cps());
		out.add(new Keystrokes());
		out.add(new Coordinates());
		out.add(new Direction());
		out.add(new ArmorStatus());
		out.add(EFFECTS);
		out.add(new Clock());
		out.add(new TextHud.Line("playtime", "Playtime", "How long you have been in this world or server.", "hourglass", false, "Played", 2, 0, -4, 22, 10, "42:10",
			() -> time(System.currentTimeMillis() - Stats.sessionStart)));
		out.add(new Memory());
		out.add(new TextHud.Line("speed", "Speedometer", "Your speed in blocks per second.", "zap", false, "~b/s", 2, 0, -4, 58, 2, "5.61",
			() -> String.format(Locale.ROOT, "%.2f", Math.sqrt(Game.I.dx() * Game.I.dx() + Game.I.dz() * Game.I.dz()) * 20)));
		out.add(new Combo());
		out.add(new TextHud.Line("reach", "Reach Display", "Distance of your last hit. It only shows it, it doesn't change your reach.", "ruler", false, "Reach", 1, 1, 0, 48, 1, "2.87",
			() -> Stats.lastReach < 0 || System.currentTimeMillis() - Stats.lastReachMs > 3000 ? "-" : String.format(Locale.ROOT, "%.2f", Stats.lastReach)));
		out.add(new ItemCounter());
		out.add(new HeldItem());
		out.add(new TextHud.Line("server", "Server Address", "Shows the server you are on.", "server", false, "", 1, 0, 0, 34, 20, "play.server.net", () -> {
			String s = Game.I.server();
			return s == null ? "Singleplayer" : Modules.STREAMER.enabled() ? "Server hidden" : s;
		}));
		out.add(new TextHud.Line("day", "Day Counter", "Which in-game day it is.", "calendar-days", false, "Day", 2, 0, -4, 76, 20, "42",
			() -> String.valueOf(Game.I.dayTime() / 24000L)));
		out.add(new TextHud.Line("pack", "Pack Display", "Shows the resource pack you are using.", "palette", false, "Pack", 2, 0, -4, 94, 40, "Default", () -> Game.I.pack()));
		out.add(new TextHud.Line("saturation", "Saturation", "Shows your hidden saturation next to hunger.", "beef", false, "Sat", 1, 2, 116, -40, 4, "12.8",
			() -> String.format(Locale.ROOT, "%.1f", Game.I.saturation())));
		out.add(new Stopwatch());
		out.add(new TextHud.Line("tps", "TPS", "How smoothly the server is running (20 is perfect).", "activity", false, "~TPS", 0, 0, 116, 4, 20, "20.0",
			() -> Seen.unknown() ? "" : Stats.tps() < 0 ? "-" : String.format(Locale.ROOT, "%.1f", Stats.tps())));
		out.add(new BlockInfo());
		out.add(new TextHud.Line("players", "Player Count", "How many players are online on the server.", "users", false, "Players", 0, 0, 4, 200, 20, "120",
			() -> Seen.unknown() ? "" : String.valueOf(Game.I.players())));
		out.add(new TextHud.Line("light", "Light Level", "Light where you stand. Monsters spawn in the dark.", "sun", false, "Light", 0, 0, 4, 182, 4, "12 block, 15 sky",
			() -> Game.I.light(false) + " block, " + Game.I.light(true) + " sky"));
		out.add(new AttackCooldown());
	}

	public static String time(long ms) {
		long s = ms / 1000;
		return s >= 3600 ? String.format("%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60) : String.format("%d:%02d", s / 60, s % 60);
	}

	public static String title(String path) {
		StringBuilder b = new StringBuilder();
		for (String p : path.split("_")) {
			if (p.isEmpty()) continue;
			if (b.length() > 0) b.append(' ');
			b.append(Character.toUpperCase(p.charAt(0))).append(p.substring(1));
		}
		return b.toString();
	}

	static int floor(double d) {
		return (int) Math.floor(d);
	}

	static int health(float f) {
		return f > 0.5f ? Theme.mix(Theme.ORANGE, Theme.GREEN, Math.min(1, f * 2 - 1)) : Theme.mix(Theme.RED, Theme.ORANGE, Math.max(0, f * 2));
	}

	static final class Cps extends TextHud {
		private final Setting.Bool right = bool("right", "Show right clicks", true);

		Cps() { super("cps", "CPS", "Counts your clicks per second.", "mouse-pointer-click", true, "~CPS", 0, 0, 4, 22); }

		@Override protected int everyTicks() { return 1; }

		@Override protected String value() { return Seen.unknown() ? "" : right.on() ? Stats.cps(false) + " | " + Stats.cps(true) : String.valueOf(Stats.cps(false)); }
	}

	static final class Keystrokes extends HudModule {
		private final Setting.Bool mouse = bool("mouse", "Show mouse buttons", true);
		private final Setting.Bool cps = bool("cps", "CPS on mouse buttons", true);
		private final Setting.Bool space = bool("space", "Show space bar", true);
		private final Setting.Color pressed = color("pressed", "Pressed color", 0xCC8B5CF6);
		private final float[] glow = new float[7];
		/** Forward, left, back, right, the mouse buttons and jump; see Stats.held. */
		private static final int[] BITS = {0, 2, 1, 3, 16, 17, 4};
		private long last;

		Keystrokes() { super("keystrokes", "Keystrokes", "Shows WASD, mouse and space as you press them.", "keyboard", false, 0, 0, 4, 60); }

		private void key(Gfx g, int i, Key k, String label, int x, int y, int kw, int kh, float step) {
			glow[i] = Math.max(0, Math.min(1, glow[i] + (Stats.held(BITS[i], k) ? step : -step)));
			g.round(x, y, x + kw, y + kh, background.on() ? Theme.mix(Style.hudBackground(), pressed.get(), glow[i]) : Theme.alpha(pressed.get(), Math.round((pressed.get() >>> 24) * glow[i])));
			g.text(label, x + (kw - g.textWidth(label)) / 2 + 1, y + (kh - 8) / 2 + 1, color(), shadow.on());
		}

		private static String name(Key k) {
			String s = k.label();
			return s.length() > 3 ? s.substring(0, 1) : s.toUpperCase(Locale.ROOT);
		}

		@Override protected void draw(Gfx g, boolean sample) {
			long now = System.nanoTime();
			float step = Math.min(1, (now - last) / 90_000_000f);
			last = now;
			Game m = Game.I;
			key(g, 0, m.forward(), name(m.forward()), 21, 0, 19, 19, step);
			key(g, 1, m.left(), name(m.left()), 0, 21, 19, 19, step);
			key(g, 2, m.back(), name(m.back()), 21, 21, 19, 19, step);
			key(g, 3, m.right(), name(m.right()), 42, 21, 19, 19, step);
			int y = 42;
			if (mouse.on()) {
				key(g, 4, m.attack(), cps.on() ? Stats.cps(false) + " L" : "LMB", 0, y, 29, 17, step);
				key(g, 5, m.use(), cps.on() ? Stats.cps(true) + " R" : "RMB", 31, y, 30, 17, step);
				y += 19;
			}
			if (space.on()) {
				key(g, 6, m.jump(), "\u2014", 0, y, 61, 11, step);
				y += 13;
			}
			w = 61;
			h = y - 2;
		}
	}

	static final class Coordinates extends HudModule {
		private final Setting.Bool biome = bool("biome", "Show biome", true);
		private final Setting.Bool nether = bool("nether", "Nether / Overworld coordinates", true);
		private final Setting.Bool decimals = bool("decimals", "Decimals", false);
		private final List<String> lines = new ArrayList<String>();
		private int width, wait;

		Coordinates() { super("coordinates", "Coordinates", "Your position, biome and matching Nether position.", "map-pin", true, 0, 0, 4, 40); }

		@Override public void tick() {
			if (--wait > 0) return;
			wait = 2;
			build();
		}

		private void build() {
			lines.clear();
			width = 0;
			if (!Game.I.inWorld()) {
				lines.add("XYZ: 128 / 64 / -256");
				lines.add("Plains");
				return;
			}
			if (Modules.STREAMER.enabled()) {
				lines.add("XYZ: hidden");
				return;
			}
			double x = Game.I.x(), y = Game.I.y(), z = Game.I.z();
			lines.add(decimals.on() ? String.format(Locale.ROOT, "XYZ: %.1f / %.1f / %.1f", x, y, z) : "XYZ: " + floor(x) + " / " + floor(y) + " / " + floor(z));
			String dim = Game.I.dimension();
			if (nether.on() && dim.equals("the_nether")) lines.add("Overworld: " + floor(x * 8) + " / " + floor(z * 8));
			else if (nether.on() && dim.equals("overworld")) lines.add("Nether: " + floor(x / 8) + " / " + floor(z / 8));
			if (biome.on()) lines.add(Game.I.biome());
		}

		@Override protected void draw(Gfx g, boolean sample) {
			if (sample) build();
			if (width == 0) for (String s : lines) width = Math.max(width, g.textWidth(s));
			box(g, width + 10, lines.size() * 10 + 5);
			for (int i = 0; i < lines.size(); i++) g.text(lines.get(i), 5, 4 + i * 10, i == 0 ? color() : Theme.MUTED, shadow.on());
		}
	}

	static final class Direction extends HudModule {
		private static final String[] NAMES = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};
		private final Setting.Bool degrees = bool("degrees", "Show degrees", true);

		Direction() { super("direction", "Direction HUD", "A compass bar at the top of the screen.", "compass", false, 1, 0, 0, 4); }

		@Override protected void draw(Gfx g, boolean sample) {
			float yaw = Game.I.inWorld() ? Game.I.cameraYaw() : 180;
			box(g, 160, degrees.on() ? 26 : 16);
			int mid = w / 2;
			for (int i = 0; i < 24; i++) {
				float d = i * 15 - yaw;
				d -= (float) Math.floor((d + 180) / 360) * 360;
				if (Math.abs(d) > 72) continue;
				int px = mid + Math.round(d);
				int a = Math.max(20, 255 - Math.round(Math.abs(d) * 3));
				if (i % 3 == 0) {
					String n = NAMES[i / 3];
					g.text(n, px - g.textWidth(n) / 2, 4, Theme.alpha(i % 6 == 0 ? color() : Theme.MUTED, a), shadow.on());
				} else {
					g.fill(px, 6, px + 1, 10, Theme.alpha(Theme.MUTED, a));
				}
			}
			g.fill(mid, 13, mid + 1, 16, Style.accent());
			if (degrees.on()) g.centeredText(Math.floorMod(Math.round(yaw), 360) + "\u00b0", mid, 16, Style.accent());
		}
	}

	static final class ArmorStatus extends HudModule {
		private final Setting.Choice layout = choice("layout", "Layout", 0, "Vertical", "Horizontal");
		private final Setting.Choice format = choice("format", "Durability", 0, "Percent", "Left", "Bar only");
		private final Setting.Bool hand = bool("hand", "Show held item", true);
		private List<Object> sampleItems;

		ArmorStatus() { super("armor", "Armor Status", "Your armor with its durability.", "shirt", true, 2, 2, -4, -4); }

		private List<Object> items(boolean sample) {
			List<Object> l = new ArrayList<Object>(5);
			if (Game.I.inWorld()) {
				for (int i = 0; i < 4; i++) if (!Game.I.empty(Game.I.armorItem(i))) l.add(Game.I.armorItem(i));
				if (hand.on() && !Game.I.empty(Game.I.hand())) l.add(Game.I.hand());
			}
			if (l.isEmpty() && sample) {
				if (sampleItems == null) {
					sampleItems = new ArrayList<Object>();
					for (String s : new String[] {"helmet", "chestplate", "leggings", "boots"}) sampleItems.add(Game.I.item("diamond_" + s));
				}
				return sampleItems;
			}
			return l;
		}

		@Override protected void draw(Gfx g, boolean sample) {
			List<Object> items = items(sample);
			if (items.isEmpty()) return;
			boolean text = !format.is(2);
			int cellW = text ? 48 : 20, cellH = 18;
			boolean vert = layout.is(0);
			box(g, vert ? cellW + 2 : cellW * items.size() + 2, vert ? cellH * items.size() + 2 : cellH + 2);
			for (int i = 0; i < items.size(); i++) {
				Object s = items.get(i);
				int x = vert ? 2 : 2 + i * cellW, y = vert ? 2 + i * cellH : 2;
				g.item(s, x, y);
				g.itemBar(s, x, y);
				int max = Game.I.maxDamage(s);
				if (text && max > 0) {
					int left = max - Game.I.damage(s);
					float f = left / (float) max;
					g.text(format.is(0) ? Math.round(f * 100) + "%" : String.valueOf(left), x + 19, y + 5, health(f), shadow.on());
				}
			}
		}
	}

	static final class PotionEffects extends HudModule {
		private final Setting.Bool names = bool("names", "Show names", true);
		private final Setting.Bool hideVanilla = bool("hide_vanilla", "Hide Minecraft's effect icons", true);

		PotionEffects() { super("effects", "Potion Effects", "Active effects with time left.", "flask-conical", true, 0, 1, 4, 0); }

		@Override protected void draw(Gfx g, boolean sample) {
			List<Game.Effect> list = Game.I.inWorld() ? Game.I.effects() : Collections.<Game.Effect>emptyList();
			if (list.isEmpty()) {
				if (sample) {
					box(g, 84, 22);
					g.text("Potion effects", 6, 7, color(), shadow.on());
				}
				return;
			}
			int width = 60;
			if (names.on()) for (Game.Effect e : list) width = Math.max(width, 28 + g.textWidth(e.name));
			box(g, width, list.size() * 22 + 2);
			int y = 2;
			for (Game.Effect e : list) {
				g.effect(e.icon, 3, y + 1);
				String t = e.infinite ? "\u221e" : time(e.ticks * 50L);
				boolean ending = !e.infinite && e.ticks < 200;
				if (names.on()) {
					g.text(e.name, 24, y + 1, color(), shadow.on());
					g.text(t, 24, y + 11, ending ? Theme.RED : Theme.MUTED, shadow.on());
				} else {
					g.text(t, 24, y + 6, ending ? Theme.RED : color(), shadow.on());
				}
				y += 22;
			}
		}
	}

	static final class Clock extends TextHud {
		private static final DateTimeFormatter H24 = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT), H12 = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH);
		private final Setting.Choice format = choice("format", "Format", 0, "24 hour", "12 hour");

		Clock() { super("clock", "Clock", "Real-world time.", "clock", false, "", 2, 0, -4, 4); }

		@Override protected int everyTicks() { return 20; }

		@Override protected String value() { return LocalTime.now().format(format.is(0) ? H24 : H12); }
	}

	static final class Memory extends TextHud {
		private final Setting.Choice format = choice("format", "Format", 0, "Percent", "Megabytes");

		Memory() { super("memory", "Memory", "How much of the game's memory is in use.", "memory-stick", false, "Mem", 2, 0, -4, 40); }

		@Override protected int everyTicks() { return 20; }

		@Override protected String value() {
			Runtime r = Runtime.getRuntime();
			long used = r.totalMemory() - r.freeMemory(), max = r.maxMemory();
			return format.is(0) ? used * 100 / max + "%" : (used >> 20) + " / " + (max >> 20) + " MB";
		}
	}

	static final class Combo extends TextHud {
		private final Setting.Bool hideZero = bool("hideZero", "Hide when there is no combo", false);

		Combo() { super("combo", "Combo Counter", "Hits you landed in a row without being hit.", "flame", false, "Combo", 1, 1, 0, 30); }

		@Override protected int everyTicks() { return 1; }

		@Override protected String value() {
			if (System.currentTimeMillis() - Stats.lastComboMs > 3000) Stats.combo = 0;
			return Stats.combo == 0 && hideZero.on() ? "" : String.valueOf(Stats.combo);
		}

		@Override protected String sampleValue() { return "3"; }
	}

	static final class ItemCounter extends HudModule {
		private final Setting.Bool arrows = bool("arrows", "Arrows", true);
		private final Setting.Bool totems = bool("totems", "Totems", true);
		private final Setting.Bool gapples = bool("gapples", "Golden apples", true);
		private final Setting.Bool pearls = bool("pearls", "Ender pearls", true);
		private final Setting.Bool held = bool("held", "Held item", false);
		private final List<Object> stacks = new ArrayList<Object>();
		private final List<String> counts = new ArrayList<String>();
		private int wait;

		ItemCounter() { super("items", "Item Counter", "Counts arrows, totems, apples and pearls you carry.", "package", false, 2, 1, -4, 0); }

		@Override public void tick() {
			if (--wait > 0) return;
			wait = 5;
			stacks.clear();
			counts.clear();
			if (arrows.on()) count("arrow");
			if (totems.on()) count("totem_of_undying");
			if (gapples.on()) count("golden_apple");
			if (pearls.on()) count("ender_pearl");
			if (held.on() && !Game.I.empty(Game.I.hand())) count(Game.I.id(Game.I.hand()));
		}

		private void count(String id) {
			Object first = null;
			int n = 0;
			for (int i = -1; i < 36; i++) {
				Object s = i < 0 ? Game.I.offhand() : Game.I.slot(i);
				if (Game.I.empty(s) || !Game.I.id(s).equals(id)) continue;
				first = s;
				n += Game.I.count(s);
			}
			if (n == 0) return;
			stacks.add(first);
			counts.add(String.valueOf(n));
		}

		@Override public boolean hasContent() { return !stacks.isEmpty(); }

		@Override protected void draw(Gfx g, boolean sample) {
			if (stacks.isEmpty()) {
				if (!sample) return;
				stacks.add(Game.I.item("arrow"));
				counts.add("64");
			}
			box(g, 42, stacks.size() * 18 + 2);
			for (int i = 0; i < stacks.size(); i++) {
				g.item(stacks.get(i), 2, 2 + i * 18);
				g.text(counts.get(i), 21, 7 + i * 18, color(), shadow.on());
			}
		}
	}

	static final class HeldItem extends HudModule {
		HeldItem() { super("held", "Held Item", "Name, amount and durability of the item in your hand.", "hand", false, 1, 2, 0, -62); }

		@Override protected void draw(Gfx g, boolean sample) {
			Object s = Game.I.inWorld() ? Game.I.hand() : null;
			if (s == null || Game.I.empty(s)) {
				if (!sample) return;
				s = Game.I.item("iron_sword");
			}
			String n = Game.I.name(s) + (Game.I.count(s) > 1 ? " x" + Game.I.count(s) : "");
			int max = Game.I.maxDamage(s);
			String d = max > 0 ? max - Game.I.damage(s) + " / " + max : null;
			int tw = Math.max(g.textWidth(n), d == null ? 0 : g.textWidth(d));
			box(g, tw + 28, 22);
			g.item(s, 3, 3);
			g.text(n, 23, d == null ? 7 : 2, color(), shadow.on());
			if (d != null) g.text(d, 23, 12, Theme.MUTED, shadow.on());
		}
	}

	static final class Stopwatch extends TextHud {
		private final Key toggle = key("stopwatch", "Start / stop the stopwatch", Game.NONE);
		private long started, total;

		Stopwatch() {
			super("stopwatch", "Stopwatch", "Start and stop a timer with a key.", "timer", false, "", 1, 0, 0, 52);
			action("reset", "Set the timer back to zero", "Reset", () -> { started = 0; total = 0; });
		}

		@Override public void tick() {
			while (toggle.clicked()) {
				long now = System.currentTimeMillis();
				if (started == 0) started = now;
				else {
					total += now - started;
					started = 0;
				}
			}
			super.tick();
		}

		@Override protected int everyTicks() { return 1; }

		@Override protected String value() {
			long t = total + (started == 0 ? 0 : System.currentTimeMillis() - started);
			return time(t) + "." + t / 100 % 10;
		}
	}

	static final class BlockInfo extends HudModule {
		private Game.Target last;

		BlockInfo() { super("blockinfo", "Block Info", "Names the block you are looking at.", "box", false, 1, 0, 0, 70); }

		@Override public void tick() { last = Game.I.block(); }

		@Override public boolean hasContent() { return last != null; }

		@Override protected void draw(Gfx g, boolean sample) {
			String n = last != null ? last.name : "Grass Block", src = last != null ? last.detail : "Minecraft";
			box(g, Math.max(g.textWidth(n), g.textWidth(src)) + 30, 24);
			g.item(last != null ? last.item : Game.I.item("grass_block"), 4, 4);
			g.text(n, 24, 3, color(), shadow.on());
			g.text(src, 24, 13, Style.accent(), shadow.on());
		}
	}

	static final class AttackCooldown extends HudModule {
		AttackCooldown() { super("cooldown", "Attack Cooldown", "A bar that fills until your next full-strength hit.", "sword", false, 1, 1, 0, 16); }

		@Override public boolean hasContent() { return Game.I.attackStrength() < 1; }

		@Override protected void draw(Gfx g, boolean sample) {
			float f = sample || !Game.I.inWorld() ? 0.6f : Game.I.attackStrength();
			box(g, 44, 6);
			g.fill(2, 2, 2 + Math.round(40 * f), 4, Style.accent());
		}
	}
}
