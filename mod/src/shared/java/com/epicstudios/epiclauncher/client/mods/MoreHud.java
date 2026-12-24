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
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The HUD boxes added in the second big update. */
public final class MoreHud {
	private static final String[] MOONS = {"Full moon", "Waning gibbous", "Last quarter", "Waning crescent", "New moon", "Waxing crescent", "First quarter", "Waxing gibbous"};

	private MoreHud() {}

	private static String f1(double d) {
		return String.format(Locale.ROOT, "%.1f", d);
	}

	private static void line(List<Module> out, String id, String name, String text, String icon, String label, int ax, int ay, float dx, float dy, int every, String sample, TextHud.Value v) {
		out.add(new TextHud.Line(id, name, text, icon, false, label, ax, ay, dx, dy, every, sample, v));
	}

	public static void addAll(List<Module> out) {
		// performance numbers
		line(out, "frametime", "Frame Time", "How long one frame takes. Lower is smoother.", "timer-reset", "~ms", 0, 0, 160, 4, 10, "6.9", () -> {
			if (Seen.unknown()) return "";
			float sum = 0;
			for (int i = 0; i < 20; i++) sum += Stats.frameMs(i);
			return f1(sum / 20);
		});
		line(out, "lows", "1% Low FPS", "FPS in your slowest moments. Shows stutter that normal FPS hides.", "trending-down", "1% low", 0, 0, 160, 22, 20, "96",
			() -> Seen.unknown() ? "" : String.valueOf(Stats.onePercentLow()));
		out.add(new Graph("fpsgraph", "FPS Graph", "Draws your frame times, so you can see every stutter.", "chart-line", 0, 0, 4, 218, false));
		out.add(new Graph("pinggraph", "Ping Graph", "Your ping over the last minute.", "chart-spline", 0, 0, 4, 262, true));
		out.add(new SystemInfo());
		line(out, "entities", "Entity Count", "How many entities are loaded around you.", "bug", "Entities", 2, 0, -4, 112, 20, "84", () -> String.valueOf(Game.I.entities()));

		// you
		line(out, "angle", "Angle", "The exact direction you look in.", "move-3d", "", 0, 0, 4, 78, 1, "90.0 / 12.5", () -> {
			float y = Game.I.yaw();
			return f1(y - Math.floor((y + 180) / 360) * 360) + " / " + f1(Game.I.pitch());
		});
		line(out, "health", "Health", "Your health as a number.", "heart", "~HP", 1, 2, -116, -40, 2, "20", () -> f1(Game.I.health()) + (Game.I.absorption() > 0 ? " +" + f1(Game.I.absorption()) : ""));
		line(out, "food", "Hunger", "Your hunger as a number.", "drumstick", "Food", 1, 2, 116, -58, 4, "18 / 20", () -> Game.I.food() + " / 20");
		line(out, "armorpoints", "Armor Points", "How much armor you wear, as a number.", "shield-half", "Armor", 1, 2, -116, -58, 4, "20", () -> String.valueOf(Game.I.armor()));
		line(out, "xp", "XP", "Your level and the way to the next one.", "sparkles", "Level", 1, 2, -116, -76, 4, "30 (45%)", () -> Game.I.level() + " (" + Math.round(Game.I.levelProgress() * 100) + "%)");
		line(out, "air", "Air", "Seconds of air left while you are under water.", "waves", "Air", 1, 2, 116, -76, 2, "12.0s", () -> Game.I.air() >= Game.I.maxAir() ? "" : f1(Math.max(0, Game.I.air()) / 20.0) + "s");
		line(out, "movement", "Movement Status", "Shows when you sprint, sneak, fly or glide.", "footprints", "", 0, 2, 4, -4, 1, "Sprinting",
			() -> Game.I.gliding() ? "Gliding" : Game.I.flying() ? "Flying" : Game.I.sneaking() ? "Sneaking" : Game.I.sprinting() ? "Sprinting" : "");
		line(out, "vspeed", "Vertical Speed", "How fast you rise or fall.", "move-vertical", "~b/s up", 2, 0, -4, 130, 2, "0.0", () -> f1(Game.I.onGround() ? 0 : Game.I.dy() * 20));
		out.add(new Flight());
		out.add(new Mount());

		// this session
		line(out, "clicks", "Click Counter", "How often you clicked since you joined.", "mouse", "~clicks", 0, 0, 4, 96, 4, "1024", () -> String.valueOf(Stats.leftClicks + Stats.rightClicks));
		line(out, "jumps", "Jump Counter", "How often you jumped since you joined.", "chevrons-up", "Jumps", 0, 0, 4, 114, 4, "37", () -> String.valueOf(Stats.jumps));
		line(out, "walked", "Distance Walked", "How far you moved since you joined.", "route", "", 0, 0, 4, 132, 10, "1.2 km", () -> Stats.distance >= 1000 ? f1(Stats.distance / 1000) + " km" : Math.round(Stats.distance) + " blocks");
		line(out, "deaths", "Death Counter", "How often you died since you joined.", "skull", "Deaths", 0, 0, 4, 150, 10, "0", () -> String.valueOf(Stats.deaths));

		// items
		out.add(new InventoryView());
		line(out, "slots", "Free Slots", "How many inventory slots are empty.", "layout-grid", "Free slots", 2, 2, -4, -100, 5, "12", () -> {
			int n = 0;
			for (int i = 0; i < 36; i++) if (Game.I.empty(Game.I.slot(i))) n++;
			return String.valueOf(n);
		});
		line(out, "blocks", "Block Counter", "How many of the block in your hand you have left.", "blocks", "~left", 1, 1, 0, 64, 2, "192", () -> {
			Object h = Game.I.hand();
			if (Game.I.empty(h) || Game.I.maxDamage(h) > 0) return "";
			String id = Game.I.id(h);
			int n = 0;
			for (int i = 0; i < 36; i++) if (!Game.I.empty(Game.I.slot(i)) && Game.I.id(Game.I.slot(i)).equals(id)) n += Game.I.count(Game.I.slot(i));
			return String.valueOf(n);
		});
		out.add(new Cooldowns());
		out.add(new Charge());
		line(out, "breaking", "Break Progress", "How far the block you are mining is broken.", "pickaxe", "~%", 1, 1, 0, 28, 1, "60", () -> Game.I.breaking() < 0 ? "" : String.valueOf(Game.I.breaking()));

		// the world
		line(out, "biome", "Biome", "The biome you are in.", "trees", "", 0, 0, 160, 40, 10, "Plains", () -> Game.I.biome());
		line(out, "chunk", "Chunk Position", "Where you stand inside the chunk.", "grid-3x3", "Chunk", 0, 0, 160, 58, 2, "4 12 in -3 7", () -> {
			if (Modules.STREAMER.enabled()) return "hidden";
			int x = HudMods.floor(Game.I.x()), z = HudMods.floor(Game.I.z());
			return (x & 15) + " " + (z & 15) + " in " + (x >> 4) + " " + (z >> 4);
		});
		line(out, "moon", "Moon Phase", "Tonight's moon. Full moon brings more slimes.", "moon", "", 2, 0, -4, 148, 40, "Full moon", () -> MOONS[(int) Math.floorMod(Game.I.dayTime() / 24000L, 8L)]);
		line(out, "forecast", "Weather Status", "Whether it rains or thunders.", "cloud-rain", "", 2, 0, -4, 166, 20, "Clear", () -> Game.I.thundering() ? "Thunder" : Game.I.raining() ? "Rain" : "Clear");
		line(out, "gametime", "Game Time", "The time of day inside Minecraft.", "sunrise", "", 2, 0, -4, 184, 5, "12:30", () -> {
			long t = Math.floorMod(Game.I.dayTime() + 6000, 24000L);
			return String.format("%02d:%02d", t / 1000, t % 1000 * 60 / 1000);
		});
		line(out, "dimension", "Dimension", "Overworld, Nether or End.", "globe", "", 2, 0, -4, 202, 20, "Overworld", () -> HudMods.title(Game.I.dimension().replace("the_", "")));
		line(out, "spawn", "Spawn Distance", "How far you are from the world's spawn point.", "house", "Spawn", 2, 0, -4, 220, 10, "340 m", () -> {
			double[] s = Game.I.spawn();
			return s == null ? "" : Math.round(Math.hypot(s[0] - Game.I.x(), s[1] - Game.I.z())) + " m";
		});
		out.add(new TargetInfo());

		// other
		out.add(new Date());
		line(out, "version", "Version", "Your Minecraft version.", "info", "", 0, 2, 4, -22, 200, "Minecraft", () -> "Minecraft " + Game.I.version());
		out.add(new Countdown());
		out.add(new Notes());
	}

	/** Bars for the last frames, or a line of pings. */
	static final class Graph extends HudModule {
		private final boolean ping;
		private final Setting.Num height = num("height", "Height", 30, 16, 60, 2, "");
		private final int[] pings = new int[60];
		private int wait;

		Graph(String id, String name, String text, String icon, int ax, int ay, float dx, float dy, boolean ping) {
			super(id, name, text, icon, false, ax, ay, dx, dy);
			this.ping = ping;
		}

		@Override public void tick() {
			if (!ping || --wait > 0) return;
			wait = 20;
			System.arraycopy(pings, 1, pings, 0, 59);
			pings[59] = Math.max(0, Game.I.ping());
		}

		@Override protected void draw(Gfx g, boolean sample) {
			if (!sample && Seen.unknown()) return;
			int h = height.i();
			box(g, 104, h + 14);
			float top = ping ? 50 : 34, sum = 0;
			if (ping) for (int p : pings) top = Math.max(top, p);
			// 60 bars cost less than one line of text
			for (int i = 0; i < 60; i++) {
				float v = ping ? pings[59 - i] : Stats.frameMs(i);
				if (sample && v == 0) v = 8 + 6 * (float) Math.sin(i * 0.7);
				sum += v;
				int bh = Math.max(1, Math.round(Math.min(1, v / top) * h)), x = 99 - Math.round(i * 1.58f);
				float bad = ping ? v / 250 : (v - 10) / 30;
				g.fill(x, 12 + h - bh, x + 1, 12 + h, HudMods.health(1 - Math.max(0, Math.min(1, bad))));
			}
			g.text(ping ? Math.round(sample ? 24 : pings[59]) + " ms" : f1(sum / 60) + " ms", 4, 3, color(), shadow.on());
		}
	}

	static final class SystemInfo extends HudModule {
		private String[] lines;
		private int width;

		SystemInfo() { super("system", "System Info", "Your graphics card, Java and processor.", "cpu", false, 2, 0, -4, 240); }

		@Override protected void draw(Gfx g, boolean sample) {
			if (lines == null) {
				lines = new String[] {Game.I.graphicsCard(), "Java " + System.getProperty("java.version"), Runtime.getRuntime().availableProcessors() + " CPU threads",
					(Runtime.getRuntime().maxMemory() >> 20) + " MB memory"};
				for (int i = 0; i < 4; i++) width = Math.max(width, g.textWidth(lines[i] = g.fit(lines[i], 180)));
			}
			box(g, width + 10, 45);
			for (int i = 0; i < 4; i++) g.text(lines[i], 5, 4 + i * 10, i == 0 ? color() : Theme.MUTED, shadow.on());
		}
	}

	/** Speed, height and angle while gliding with an elytra. */
	static final class Flight extends HudModule {
		private String a = "Speed 32.1 b/s", b = "Height 140", c = "Pitch 12\u00b0";

		Flight() { super("flight", "Elytra HUD", "Speed, height, pitch and elytra durability while you glide.", "bird", false, 1, 1, 90, 0); }

		@Override public boolean hasContent() { return Game.I.gliding(); }

		@Override public void tick() {
			if (!Game.I.gliding()) return;
			double v = Math.sqrt(Game.I.dx() * Game.I.dx() + Game.I.dy() * Game.I.dy() + Game.I.dz() * Game.I.dz()) * 20;
			a = "Speed " + f1(v) + " b/s";
			b = "Height " + Math.round(Game.I.y());
			c = "Pitch " + Math.round(-Game.I.pitch()) + "\u00b0";
			Object e = Game.I.armorItem(1);
			int max = Game.I.maxDamage(e);
			if (max > 0) c += "  " + (max - Game.I.damage(e)) * 100 / max + "% left";
		}

		@Override protected void draw(Gfx g, boolean sample) {
			box(g, Math.max(90, g.textWidth(c) + 10), 35);
			g.text(a, 5, 4, color(), shadow.on());
			g.text(b, 5, 14, color(), shadow.on());
			g.text(c, 5, 24, Theme.MUTED, shadow.on());
		}
	}

	static final class Mount extends HudModule {
		private Game.Target t;

		Mount() { super("mount", "Horse Stats", "Health, speed and jump height of what you ride.", "paw-print", false, 1, 2, 0, -90); }

		@Override public void tick() { t = Game.I.mount(); }

		@Override public boolean hasContent() { return t != null; }

		@Override protected void draw(Gfx g, boolean sample) {
			String n = t == null ? "Horse" : t.name;
			String l = t == null ? "30 HP   11.2 b/s   jump 3.4" : Math.round(t.health) + " HP" + (t.speed > 0 ? "   " + f1(t.speed) + " b/s" : "") + (t.jump > 0 ? "   jump " + f1(t.jump) : "");
			box(g, Math.max(g.textWidth(n), g.textWidth(l)) + 10, 25);
			g.text(n, 5, 4, color(), shadow.on());
			g.text(l, 5, 14, Theme.MUTED, shadow.on());
		}
	}

	static final class TargetInfo extends HudModule {
		private Game.Target t;

		TargetInfo() { super("target", "Mob Info", "Name and health of the mob you look at. Health of players stays hidden.", "scan-eye", false, 1, 0, 0, 98); }

		@Override public void tick() { t = Game.I.entity(); }

		@Override public boolean hasContent() { return t != null; }

		@Override protected void draw(Gfx g, boolean sample) {
			String n = t == null ? "Zombie" : t.name;
			float hp = t == null ? 14 : t.player ? -1 : t.health, max = t == null ? 20 : t.maxHealth;
			boolean bar = hp >= 0 && max > 0;
			String l = bar ? f1(hp) + " / " + Math.round(max) : "";
			box(g, Math.max(90, g.textWidth(n) + g.textWidth(l) + 20), bar ? 20 : 15);
			g.text(n, 5, 4, color(), shadow.on());
			if (!bar) return;
			g.text(l, w - 5 - g.textWidth(l), 4, Theme.MUTED, shadow.on());
			g.fill(5, 14, w - 5, 16, 0x50FFFFFF);
			g.fill(5, 14, 5 + Math.round((w - 10) * Math.min(1, hp / max)), 16, HudMods.health(hp / max));
		}
	}

	static final class InventoryView extends HudModule {
		InventoryView() { super("inventory", "Inventory HUD", "Shows your inventory on the screen.", "backpack", false, 2, 2, -60, -4); }

		@Override protected void draw(Gfx g, boolean sample) {
			box(g, 166, 58);
			if (!Game.I.inWorld()) return;
			for (int i = 0; i < 27; i++) {
				Object s = Game.I.slot(i + 9);
				if (Game.I.empty(s)) continue;
				int x = 3 + i % 9 * 18, y = 3 + i / 9 * 18;
				g.item(s, x, y);
				g.itemBar(s, x, y);
			}
		}
	}

	/** Items such as ender pearls that can't be used again yet. */
	static final class Cooldowns extends HudModule {
		private final List<Object> items = new ArrayList<Object>();
		private final List<Float> left = new ArrayList<Float>();

		Cooldowns() { super("cooldowns", "Item Cooldowns", "Shows when pearls, shields and other items are ready again.", "alarm-clock", false, 1, 1, 0, 84); }

		@Override public void tick() {
			items.clear();
			left.clear();
			for (int i = 0; i < 9; i++) {
				Object s = Game.I.slot(i);
				float c = Game.I.empty(s) ? 0 : Game.I.cooldown(s);
				if (c > 0) {
					items.add(s);
					left.add(c);
				}
			}
		}

		@Override public boolean hasContent() { return !items.isEmpty(); }

		@Override protected void draw(Gfx g, boolean sample) {
			int n = Math.max(1, items.size());
			box(g, n * 20 + 2, 24);
			for (int i = 0; i < n; i++) {
				g.item(items.isEmpty() ? Game.I.item("ender_pearl") : items.get(i), 3 + i * 20, 2);
				g.fill(3 + i * 20, 20, 3 + i * 20 + Math.round(16 * (items.isEmpty() ? 0.5f : left.get(i))), 22, Style.accent());
			}
		}
	}

	static final class Charge extends HudModule {
		Charge() { super("charge", "Bow Charge", "Shows when your bow is fully drawn.", "bow-arrow", false, 1, 1, 0, 24); }

		@Override public boolean hasContent() { return Game.I.using() > 0 && Game.I.id(Game.I.hand()).equals("bow"); }

		@Override protected void draw(Gfx g, boolean sample) {
			float t = (sample && !Game.I.inWorld() ? 12 : Game.I.using()) / 20f, f = Math.min(1, (t * t + t * 2) / 3);
			box(g, 44, 6);
			g.fill(2, 2, 2 + Math.round(40 * f), 4, f >= 1 ? Theme.GREEN : Style.accent());
		}
	}

	static final class Date extends TextHud {
		private final Setting.Choice format = choice("format", "Format", 0, "23 Dec 2026", "2026-12-23", "23/12/2026", "12/23/2026", "Wednesday");
		private static final String[] PATTERNS = {"d MMM yyyy", "yyyy-MM-dd", "dd/MM/yyyy", "MM/dd/yyyy", "EEEE"};

		Date() { super("date", "Date", "Today's date.", "calendar", false, "", 2, 0, -4, 258); }

		@Override protected int everyTicks() { return 100; }

		@Override protected String value() { return LocalDate.now().format(DateTimeFormatter.ofPattern(PATTERNS[format.get()], Locale.ENGLISH)); }
	}

	static final class Countdown extends TextHud {
		private final Key toggle = key("countdown", "Start / stop the countdown", Game.NONE);
		private final Setting.Num minutes = num("minutes", "Minutes", 5, 0, 120, 1, "");
		private final Setting.Num seconds = num("seconds", "Seconds", 0, 0, 55, 5, "");
		private long end;

		Countdown() { super("countdown", "Countdown", "Counts down and rings when the time is up. Good for events and brewing.", "alarm-clock-check", false, "", 1, 0, 0, 122); }

		@Override public void tick() {
			while (toggle.clicked()) end = end != 0 ? 0 : System.currentTimeMillis() + (minutes.i() * 60 + seconds.i()) * 1000L;
			if (end != 0 && System.currentTimeMillis() >= end) {
				end = 0;
				Game.I.sound("alert");
				Game.I.actionBar("Time is up!");
			}
			super.tick();
		}

		@Override protected String value() { return HudMods.time(end == 0 ? (minutes.i() * 60 + seconds.i()) * 1000L : Math.max(0, end - System.currentTimeMillis()) + 999); }
	}

	static final class Notes extends HudModule {
		private final Setting.Text[] lines = {text("line1", "Line 1", "My goals"), text("line2", "Line 2", ""), text("line3", "Line 3", ""), text("line4", "Line 4", "")};

		Notes() { super("notes", "Notes", "Your own text on the screen, up to four lines.", "notebook-pen", false, 0, 1, 4, 60); }

		@Override protected void draw(Gfx g, boolean sample) {
			int n = 0, width = 30;
			for (Setting.Text t : lines) if (!t.get().isEmpty()) {
				n++;
				width = Math.max(width, g.textWidth(t.get()));
			}
			if (n == 0) return;
			box(g, width + 10, n * 10 + 5);
			int y = 4;
			for (Setting.Text t : lines) if (!t.get().isEmpty()) {
				g.text(t.get(), 5, y, y == 4 ? color() : Theme.MUTED, shadow.on());
				y += 10;
			}
		}
	}
}
