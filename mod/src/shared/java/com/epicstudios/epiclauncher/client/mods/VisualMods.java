package com.epicstudios.epiclauncher.client.mods;

import com.epicstudios.epiclauncher.Gfx;
import com.epicstudios.epiclauncher.client.Game;
import com.epicstudios.epiclauncher.client.Key;
import com.epicstudios.epiclauncher.client.Module;
import com.epicstudios.epiclauncher.client.Setting;
import com.epicstudios.epiclauncher.client.rewind.Seen;
import com.epicstudios.epiclauncher.client.Waypoints;
import com.epicstudios.epiclauncher.client.ui.WaypointsPage;
import com.epicstudios.epiclauncher.client.rewind.Playback;
import java.util.Locale;

/** Mods that change how the game looks. The mixins ask these objects what to do. */
public final class VisualMods {
	private VisualMods() {}

	public static final class Zoom extends Module {
		private final Key key = key("zoom", "Zoom", 'C');
		private final Setting.Num amount = num("amount", "Zoom", 4, 1.5, 12, 0.5, "x");
		private final Setting.Bool smooth = bool("smooth", "Smooth zoom", true);
		private final Setting.Bool scroll = bool("scroll", "Scroll to zoom further", true);
		private final Setting.Bool sensitivity = bool("sensitivity", "Slower mouse while zoomed", true);
		private double extra = 1, current = 1;
		private long last;

		public Zoom() {
			super("zoom", "Zoom", "Hold a key to look closer. Scroll to go further.", Category.VISUAL, "zoom-in", true);
		}

		public boolean active() {
			return enabled() && key.down() && Game.I.inWorld();
		}

		/** Called once per frame with the normal field of view. */
		public float fov(float fov) {
			if (Seen.now != null) return fov / Math.max(1, Seen.now[Seen.ZOOM]);
			if (!enabled()) return fov;
			boolean on = active();
			if (!on) extra = 1;
			double target = on ? amount.get() * extra : 1;
			long now = System.nanoTime();
			double dt = Math.min(0.1, (now - last) / 1e9);
			last = now;
			current = smooth.on() ? current + (target - current) * (1 - Math.exp(-dt * 16)) : target;
			if (Math.abs(current - 1) < 0.002) current = 1;
			return (float) (fov / current);
		}

		public boolean scrolled(double y) {
			if (!active() || !scroll.on()) return false;
			extra = Math.max(0.4, Math.min(12, extra * (y > 0 ? 1.15 : 1 / 1.15)));
			return true;
		}

		/** How much closer everything looks right now; 1 is normal. */
		public float factor() {
			return enabled() ? (float) current : 1;
		}

		public double mouse() {
			return enabled() && sensitivity.on() ? 1 / current : 1;
		}
	}

	public static final class Freelook extends Module {
		private final Key key = key("freelook", "Freelook", Game.LALT);
		private final Setting.Choice mode = choice("mode", "Key", 0, "Hold", "Toggle");
		private final Setting.Bool invert = bool("invert", "Invert up and down", false);
		private boolean active, wasDown;
		private float yaw, pitch;
		private int before = -1;

		public Freelook() {
			super("freelook", "Freelook", "Look around your player without turning. Turned off by itself on servers that ban it, like Hypixel.", Category.VISUAL, "rotate-3d", true);
		}

		private static boolean banned() {
			String s = Game.I.server();
			String ip = s == null ? "" : s.toLowerCase(Locale.ROOT).replaceAll(":\\d+$", "");
			return ip.equals("hypixel.net") || ip.endsWith(".hypixel.net");
		}

		@Override public void tick() {
			boolean down = key.down();
			boolean want = mode.is(0) ? down : active != (down && !wasDown);
			wasDown = down;
			if (want != active) set(want && !banned());
		}

		private void set(boolean on) {
			if (on == active) return;
			active = on;
			if (on) {
				yaw = Game.I.yaw();
				pitch = Game.I.pitch();
				before = Game.I.perspective();
				Game.I.perspective(1);
			} else if (before >= 0) {
				Game.I.perspective(before);
			}
		}

		@Override public void onDisable() { set(false); }

		public void leaveWorld() { set(false); }

		public boolean active() { return active; }

		/** Lets a replay turn the camera the way it was turned in the recording. */
		public void replay(boolean on, float yaw, float pitch) {
			active = on;
			this.yaw = yaw;
			this.pitch = pitch;
		}

		/** Takes the mouse movement that would have turned the player. */
		public void turn(double dx, double dy) {
			yaw += (float) dx * 0.15f;
			pitch = Math.max(-90, Math.min(90, pitch + (float) dy * (invert.on() ? -0.15f : 0.15f)));
		}

		public float yaw() { return yaw; }

		public float pitch() { return pitch; }
	}

	public static final class Fullbright extends Module {
		private final Setting.Num level = num("level", "Brightness", 100, 10, 100, 5, "%");

		public Fullbright() { super("fullbright", "Fullbright", "See clearly in caves and at night.", Category.VISUAL, "lightbulb", false); }

		public float gamma(float normal) { return enabled() ? Math.max(normal, level.f() / 100 * 15) : normal; }
	}

	public static final class Crosshair extends Module {
		private final Setting.Choice shape = choice("shape", "Shape", 0, "Cross", "Cross and dot", "Dot", "Circle", "T shape", "Square");
		private final Setting.Num length = num("length", "Length", 8, 1, 24, 1, "");
		private final Setting.Num gap = num("gap", "Gap", 4, 0, 20, 1, "");
		private final Setting.Num thickness = num("thickness", "Thickness", 2, 1, 8, 1, "");
		private final Setting.Color colour = color("color", "Color", 0xFFFFFFFF);
		private final Setting.Bool outline = bool("outline", "Outline", true);
		private final Setting.Bool target = bool("target", "Change color on players and mobs", true);
		private final Setting.Color targetColour = color("targetColor", "Target color", 0xFFEF4444);
		private final Setting.Bool third = bool("third", "Show in third person", false);

		public Crosshair() { super("crosshair", "Crosshair", "Draw your own crosshair: shape, size, gap and color.", Category.VISUAL, "crosshair", false); }

		public void draw(Gfx g) {
			if (!third.on() && Game.I.perspective() != 0) return;
			drawAt(g, g.width() / 2f, g.height() / 2f, Game.I.aimingAtMob());
		}

		/** Units are half GUI pixels, so thin lines are possible. */
		public void drawAt(Gfx g, float cx, float cy, boolean onTarget) {
			int c = onTarget && target.on() ? targetColour.get() : colour.get();
			g.push(cx, cy, 0.5f);
			if (outline.on()) shape(g, 0xB0000000 & (c | 0xFFFFFF), 1);
			shape(g, c, 0);
			g.pop();
		}

		private void shape(Gfx g, int c, int o) {
			int t = thickness.i(), a = -t / 2, b = a + t, s = gap.i(), l = length.i();
			if (shape.is(0) || shape.is(1) || shape.is(4)) {
				g.fill(-s - l - o + a, a - o, -s + o + a, b + o, c);
				g.fill(s - o + b, a - o, s + l + o + b, b + o, c);
				g.fill(a - o, s - o + b, b + o, s + l + o + b, c);
				if (!shape.is(4)) g.fill(a - o, -s - l - o + a, b + o, -s + o + a, c);
			}
			if (shape.is(1) || shape.is(2)) g.fill(a - o, a - o, b + o, b + o, c);
			int r = Math.max(2, s + l / 2);
			if (shape.is(5)) {
				g.fill(-r - o, -r - o, r + o, -r + t + o, c);
				g.fill(-r - o, r - t - o, r + o, r + o, c);
				g.fill(-r - o, -r + t + o, -r + t + o, r - t - o, c);
				g.fill(r - t - o, -r + t + o, r + o, r - t - o, c);
			}
			if (shape.is(3)) {
				// one span per row, so the circle has no overlapping pixels
				int out = r + o, in = r - t - o;
				for (int y = -out; y < out; y++) {
					double m = y + 0.5;
					int x1 = (int) Math.round(Math.sqrt(Math.max(0, out * out - m * m)));
					int x0 = Math.abs(m) >= in ? 0 : (int) Math.round(Math.sqrt(in * in - m * m));
					if (x0 == 0) g.fill(-x1, y, x1, y + 1, c);
					else {
						g.fill(-x1, y, -x0, y + 1, c);
						g.fill(x0, y, x1, y + 1, c);
					}
				}
			}
		}
	}

	public static final class BlockOutline extends Module {
		public final Setting.Color colour = color("color", "Color", 0xFF8B5CF6);
		public final Setting.Num width = num("width", "Line width", 3, 1, 10, 0.5, "");

		public BlockOutline() { super("outline", "Block Outline", "Color and thickness of the box around the block you look at.", Category.VISUAL, "square-dashed", false); }
	}

	public static final class Hitboxes extends Module {
		public Hitboxes() { super("hitboxes", "Hitboxes", "Shows entity hitboxes, like F3 + B.", Category.VISUAL, "scan", false); }

		@Override public void onEnable() { Game.I.hitboxes(true); }

		@Override public void onDisable() { Game.I.hitboxes(false); }
	}

	public static final class LowFire extends Module {
		public final Setting.Num height = num("height", "Lower the fire by", 60, 0, 100, 5, "%");
		public final Setting.Bool hide = bool("hide", "Hide the fire completely", false);

		public LowFire() { super("lowfire", "Fire Control", "Lowers or hides the fire that covers your screen.", Category.VISUAL, "flame-kindling", true); }
	}

	public static final class LowShield extends Module {
		public final Setting.Num height = num("height", "Lower the shield by", 40, 0, 100, 5, "%");
		public final Setting.Num size = num("size", "Shield size", 100, 40, 120, 5, "%");

		public LowShield() { super("lowshield", "Shield Control", "Lowers and shrinks your shield so you can see more.", Category.VISUAL, "shield", true); }
	}

	/**
	 * A player's shield drops on your screen although it is still up when the news "is blocking" comes before the news
	 * "holds a shield", or when the shield gets damaged. The mod trusts what the server says about blocking.
	 */
	public static final class ShieldFix extends Module {
		public ShieldFix() { super("shieldfix", "Shield Fix", "Other players' shields no longer glitch: you see them up exactly when the server says so.", Category.VISUAL, "shield", true); }
	}

	public static final class HandView extends Module {
		public final Setting.Num x = num("x", "Left / right", 0, -50, 50, 1, "");
		public final Setting.Num y = num("y", "Down / up", 0, -50, 50, 1, "");
		public final Setting.Num z = num("z", "Far / near", 0, -50, 50, 1, "");
		public final Setting.Num size = num("size", "Size", 100, 30, 150, 5, "%");

		public HandView() { super("handview", "Hand View", "Move and resize the item in your hand.", Category.VISUAL, "hand-grab", false); }
	}

	public static final class HitColor extends Module {
		public final Setting.Color colour = color("color", "Color", 0xB38B5CF6);

		public HitColor() { super("hitcolor", "Hit Color", "The color entities flash when they get hit.", Category.VISUAL, "droplet", false); }

		/** Colour for the hurt overlay; the texture's alpha is how much of the skin stays. */
		public int overlay() {
			if (!enabled()) return 0xB2FF0000;
			int c = colour.steady();
			return (255 - (c >>> 24)) << 24 | c & 0xFFFFFF;
		}
	}

	public static final class TimeChanger extends Module {
		private static final int[] TIMES = {23200, 6000, 12400, 18000};
		private final Setting.Choice preset = choice("preset", "Time", 1, "Sunrise", "Noon", "Sunset", "Midnight", "Custom");
		private final Setting.Num custom = num("custom", "Custom time", 6000, 0, 23900, 100, "");

		public TimeChanger() {
			super("time", "Time Changer", "Pick the time of day you see. Only you see it.", Category.VISUAL, "sun-moon", false);
			custom.when(() -> preset.is(4));
		}

		public long time(long real) {
			if (!enabled()) return real;
			long t = preset.is(4) ? custom.i() : TIMES[preset.get()];
			return real - Math.floorMod(real, 24000L) + t;
		}
	}

	public static final class WeatherChanger extends Module {
		private final Setting.Choice weather = choice("weather", "Weather", 0, "Clear", "Rain", "Thunder");

		public WeatherChanger() { super("weather", "Weather Changer", "Pick the weather you see. Clear also saves FPS in rain.", Category.VISUAL, "cloud-sun", false); }

		public float rain(float real) { return enabled() ? weather.is(0) ? 0 : 1 : real; }

		public float thunder(float real) { return enabled() ? weather.is(2) ? 1 : 0 : real; }
	}

	public static final class FovChanger extends Module {
		private final Setting.Num sprint = num("sprint", "FOV change from sprinting and effects", 0, 0, 100, 5, "%");

		public FovChanger() { super("fov", "FOV Changer", "Stops sprinting, speed and bows from changing your view.", Category.VISUAL, "expand", false); }

		public float modifier(float real) { return enabled() ? 1 + (real - 1) * sprint.f() / 100 : real; }
	}

	public static final class NoHurtCam extends Module {

		public NoHurtCam() { super("hurtcam", "No Hurt Cam", "Removes the camera shake when you take damage.", Category.VISUAL, "video-off", false); }
	}

	/** The numbers and colours; Sidebar puts them to work. */
	public static final class ScoreboardMod extends Module {
		public final Setting.Bool hide = bool("hide", "Hide the scoreboard", false);
		public final Setting.Bool numbers = bool("numbers", "Show red numbers", false);
		public final Setting.Bool title = bool("title", "Show the title", true);
		public final Setting.Num size = num("size", "Size", 1, 0.5, 2, 0.05, "x");
		public final Setting.Num left = num("left", "Move left", 0, 0, 100, 1, "%");
		public final Setting.Num offset = num("offset", "Move up / down", 0, -200, 200, 2, "");
		public final Setting.Bool background = bool("background", "Background", true);
		public final Setting.Color fill = color("fill", "Background color", 0x50000000);
		public final Setting.Color head = color("head", "Title background", 0x60000000);
		public final Setting.Color text = add(new Setting.Color("text", "Text color", 0xFFFFFFFF, false));
		public final Setting.Bool shadow = bool("shadow", "Text shadow", false);
		public final Setting.Bool border = bool("border", "Border", false);
		public final Setting.Color line = color("line", "Border color", 0xFF8B5CF6);
		public final Setting.Num width = num("width", "Border width", 1, 1, 4, 1, "");

		public ScoreboardMod() {
			super("scoreboard", "Scoreboard", "Size, place, colors, border, title and numbers of the scoreboard.", Category.VISUAL, "list-ordered", false);
			fill.when(background::on);
			head.when(() -> background.on() && title.on());
			line.when(border::on);
			width.when(border::on);
		}
	}

	public static final class BossBar extends Module {
		public final Setting.Bool hide = bool("hide", "Hide boss bars", false);
		public final Setting.Num size = num("size", "Size", 0.8, 0.4, 1.5, 0.05, "x");
		public final Setting.Num offset = num("offset", "Move down", 0, 0, 150, 2, "");

		public BossBar() { super("bossbar", "Boss Bar", "Resize, move or hide boss bars.", Category.VISUAL, "rectangle-ellipsis", false); }
	}

	public static final class TabEditor extends Module {
		public TabEditor() { super("tab", "Tab Ping", "Shows ping as a number in the player list.", Category.VISUAL, "signal", true); }

		public static int colour(int ping) {
			return ping < 0 ? 0xFF9AA1AD : ping < 80 ? 0xFF22C55E : ping < 160 ? 0xFFFACC15 : ping < 300 ? 0xFFF59E0B : 0xFFEF4444;
		}
	}

	public static final class Nametags extends Module {
		private final Setting.Bool own = bool("own", "Your own name in third person (F5)", true);
		private final Setting.Bool hide = bool("hide", "Hide other players' names", false);

		public Nametags() { super("nametags", "Nametags", "See your own name above your head in F5, and hide the names of other players.", Category.VISUAL, "tags", true); }

		/** Whether a player's name is drawn above their head. normal: what Minecraft would do. */
		public boolean shows(boolean normal, boolean self, boolean invisible) {
			if (!enabled() || Playback.active() != null) return normal;
			if (!self) return normal && !hide.on();
			// the inventory and other screens draw the player too, without a name
			return normal || own.on() && !invisible && Game.I.perspective() != 0 && !Game.I.hudHidden() && (Game.I.screen() == null || Game.I.chatOpen());
		}
	}

	public static final class CleanView extends Module {
		public final Setting.Bool overlays = bool("overlays", "Hide pumpkin and frost overlays", true);
		public final Setting.Bool vignette = bool("vignette", "Hide dark screen edges", true);

		public CleanView() { super("cleanview", "Clean View", "Hides overlays that cover the screen.", Category.VISUAL, "eye", false); }
	}

	public static final class WaypointsMod extends Module {
		private static final int[] COLOURS = {0xFF8B5CF6, 0xFFEC4899, 0xFFF59E0B, 0xFF22C55E, 0xFF3B82F6, 0xFFEF4444};
		private final Key add = key("waypoint", "Add a waypoint here", 'B');
		private final Setting.Num distance = num("distance", "Show within", 5000, 100, 10000, 100, " blocks");
		private final Setting.Bool beside = bool("names", "Always show names", true);

		/** There are waypoints to show around here, in view or not. */
		public boolean near;

		public WaypointsMod() {
			super("waypoints", "Waypoints", "Mark places and see them through the world with their distance.", Category.UTILITY, "map-pinned", true);
			action("manage", "Your waypoints in this world", "Open list", () -> Game.I.show(new WaypointsPage(Game.I.screen())));
		}

		public static Waypoints.Point addHere() {
			Waypoints.Point p = new Waypoints.Point();
			p.world = Game.I.world();
			p.dimension = "minecraft:" + Game.I.dimension();
			p.x = Math.floor(Game.I.x()) + 0.5;
			p.y = Game.I.y() + 1;
			p.z = Math.floor(Game.I.z()) + 0.5;
			int n = 1;
			for (Waypoints.Point w : Waypoints.ALL) if (w.world.equals(p.world)) n++;
			p.name = "Waypoint " + n;
			p.color = COLOURS[(n - 1) % COLOURS.length];
			Waypoints.ALL.add(p);
			com.epicstudios.epiclauncher.client.ClientConfig.changed();
			return p;
		}

		@Override public void tick() {
			while (add.clicked()) {
				Waypoints.Point p = addHere();
				Game.I.actionBar("Waypoint added: " + p.name);
			}
		}

		public void draw(Gfx g) {
			near = false;
			if (Waypoints.ALL.isEmpty()) return;
			String world = Game.I.world(), dim = "minecraft:" + Game.I.dimension();
			double[] cam = Game.I.camera();
			for (Waypoints.Point p : Waypoints.ALL) {
				if (!p.world.equals(world) || !p.dimension.equals(dim)) continue;
				double dx = p.x - cam[0], dy = p.y - cam[1], dz = p.z - cam[2];
				double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
				if (dist > distance.get()) continue;
				near = true;
				// far points are projected from closer by, so they stay inside the view distance
				double k = dist > 100 ? 100 / dist : 1;
				float[] at = Game.I.project(cam[0] + dx * k, cam[1] + dy * k, cam[2] + dz * k);
				if (at == null) continue;
				float sx = at[0], sy = at[1];
				boolean near = Math.abs(sx - g.width() / 2f) < 30 && Math.abs(sy - g.height() / 2f) < 30;
				g.push(sx, sy, 1);
				g.fill(-3, -3, 3, 3, 0xC0000000);
				g.fill(-2, -2, 2, 2, p.color);
				if (beside.on() || near) {
					String t = p.name + "  " + (dist >= 1000 ? String.format(Locale.ROOT, "%.1fkm", dist / 1000) : Math.round(dist) + "m");
					int tw = g.textWidth(t);
					g.round(-tw / 2 - 4, 6, tw / 2 + 4, 19, 0x90000000);
					g.text(t, -tw / 2, 9, p.color, true);
				}
				g.pop();
			}
		}
	}
}
