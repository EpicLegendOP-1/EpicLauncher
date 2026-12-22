package com.epicstudios.epiclauncher.client.mods;

import com.epicstudios.epiclauncher.Gfx;
import com.epicstudios.epiclauncher.client.Module;
import com.epicstudios.epiclauncher.client.Setting;
import com.epicstudios.epiclauncher.client.Waypoints;
import com.epicstudios.epiclauncher.client.ui.WaypointsScreen;
import com.epicstudios.epiclauncher.platform.Platform;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.Locale;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** Mods that change how the game looks. The mixins ask these objects what to do. */
public final class VisualMods {
	private VisualMods() {}

	public static final class Zoom extends Module {
		private final KeyMapping key = Platform.key("zoom", InputConstants.KEY_C);
		private final Setting.Num amount = num("amount", "Zoom", 4, 1.5, 12, 0.5, "x");
		private final Setting.Bool smooth = bool("smooth", "Smooth zoom", true);
		private final Setting.Bool scroll = bool("scroll", "Scroll to zoom further", true);
		private final Setting.Bool sensitivity = bool("sensitivity", "Slower mouse while zoomed", true);
		private double extra = 1, current = 1;
		private long last;

		public Zoom() {
			super("zoom", "Zoom", "Hold a key to look closer. Scroll to go further.", Category.VISUAL, Items.SPYGLASS, true);
			keys.add(key);
		}

		public boolean active() {
			return enabled() && key.isDown() && mc.player != null;
		}

		/** Called once per frame with the normal field of view. */
		public float fov(float fov) {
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

		public double mouse() {
			return enabled() && sensitivity.on() ? 1 / current : 1;
		}
	}

	public static final class Freelook extends Module {
		private final KeyMapping key = Platform.key("freelook", InputConstants.KEY_LALT);
		private final Setting.Choice mode = choice("mode", "Key", 0, "Hold", "Toggle");
		private final Setting.Bool invert = bool("invert", "Invert up and down", false);
		private boolean active, wasDown;
		private float yaw, pitch;
		private CameraType before;

		public Freelook() {
			super("freelook", "Freelook", "Look around your player without turning. Turned off by itself on servers that ban it, like Hypixel.", Category.VISUAL, Items.ENDER_EYE, true);
			keys.add(key);
		}

		private static boolean banned() {
			ServerData s = mc.getCurrentServer();
			String ip = s == null ? "" : s.ip.toLowerCase(Locale.ROOT).replaceAll(":\\d+$", "");
			return ip.equals("hypixel.net") || ip.endsWith(".hypixel.net");
		}

		@Override public void tick() {
			boolean down = key.isDown();
			boolean want = mode.is(0) ? down : active != (down && !wasDown);
			wasDown = down;
			if (want != active) set(want && !banned());
		}

		private void set(boolean on) {
			if (on == active) return;
			active = on;
			if (on) {
				yaw = mc.player.getYRot();
				pitch = mc.player.getXRot();
				before = mc.options.getCameraType();
				mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			} else if (before != null) {
				mc.options.setCameraType(before);
			}
		}

		@Override public void onDisable() { set(false); }

		public void leaveWorld() { set(false); }

		public boolean active() { return active; }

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

		public Fullbright() { super("fullbright", "Fullbright", "See clearly in caves and at night.", Category.VISUAL, Items.GLOWSTONE, false); }

		public float gamma(float normal) { return enabled() ? Math.max(normal, level.f() / 100 * 15) : normal; }
	}

	public static final class Crosshair extends Module {
		private final Setting.Choice shape = choice("shape", "Shape", 0, "Cross", "Cross and dot", "Dot", "Circle", "T shape", "Square");
		private final Setting.Num length = num("length", "Length", 8, 1, 24, 1, "");
		private final Setting.Num gap = num("gap", "Gap", 4, 0, 20, 1, "");
		private final Setting.Num thickness = num("thickness", "Thickness", 2, 1, 8, 1, "");
		private final Setting.Color colour = color("colour", "Colour", 0xFFFFFFFF);
		private final Setting.Bool outline = bool("outline", "Outline", true);
		private final Setting.Bool target = bool("target", "Change colour on players and mobs", true);
		private final Setting.Color targetColour = color("targetColour", "Target colour", 0xFFEF4444);
		private final Setting.Bool third = bool("third", "Show in third person", false);

		public Crosshair() { super("crosshair", "Crosshair", "Draw your own crosshair: shape, size, gap and colour.", Category.VISUAL, Items.TARGET, false); }

		public void draw(Gfx g) {
			if (!third.on() && !mc.options.getCameraType().isFirstPerson()) return;
			drawAt(g, g.width() / 2f, g.height() / 2f, mc.crosshairPickEntity instanceof LivingEntity);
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
		public final Setting.Color colour = color("colour", "Colour", 0xFF8B5CF6);
		public final Setting.Num width = num("width", "Line width", 3, 1, 10, 0.5, "");

		public BlockOutline() { super("outline", "Block Outline", "Colour and thickness of the box around the block you look at.", Category.VISUAL, Items.AMETHYST_BLOCK, false); }
	}

	public static final class Hitboxes extends Module {
		public Hitboxes() { super("hitboxes", "Hitboxes", "Shows entity hitboxes, like F3 + B.", Category.VISUAL, Items.ARMOR_STAND, false); }

		@Override public void onEnable() { Platform.hitboxes(true); }

		@Override public void onDisable() { Platform.hitboxes(false); }
	}

	public static final class LowFire extends Module {
		public final Setting.Num height = num("height", "Lower the fire by", 60, 0, 100, 5, "%");
		public final Setting.Bool hide = bool("hide", "Hide the fire completely", false);

		public LowFire() { super("lowfire", "Fire Control", "Lowers or hides the fire that covers your screen.", Category.VISUAL, Items.CAMPFIRE, true); }
	}

	public static final class LowShield extends Module {
		public final Setting.Num height = num("height", "Lower the shield by", 40, 0, 100, 5, "%");
		public final Setting.Num size = num("size", "Shield size", 100, 40, 120, 5, "%");

		public LowShield() { super("lowshield", "Shield Control", "Lowers and shrinks your shield so you can see more.", Category.VISUAL, Items.SHIELD, true); }
	}

	public static final class HandView extends Module {
		public final Setting.Num x = num("x", "Left / right", 0, -50, 50, 1, "");
		public final Setting.Num y = num("y", "Down / up", 0, -50, 50, 1, "");
		public final Setting.Num z = num("z", "Far / near", 0, -50, 50, 1, "");
		public final Setting.Num size = num("size", "Size", 100, 30, 150, 5, "%");

		public HandView() { super("handview", "Hand View", "Move and resize the item in your hand.", Category.VISUAL, Items.NETHERITE_SWORD, false); }
	}

	public static final class HitColor extends Module {
		public final Setting.Color colour = color("colour", "Colour", 0xB38B5CF6);

		public HitColor() { super("hitcolor", "Hit Color", "The colour entities flash when they get hit.", Category.VISUAL, Items.REDSTONE_BLOCK, false); }

		/** Colour for the hurt overlay; the texture's alpha is how much of the skin stays. */
		public int overlay() {
			if (!enabled()) return 0xB2FF0000;
			int c = colour.get();
			return (255 - (c >>> 24)) << 24 | c & 0xFFFFFF;
		}
	}

	public static final class TimeChanger extends Module {
		private final Setting.Choice preset = choice("preset", "Time", 1, "Sunrise", "Noon", "Sunset", "Midnight", "Custom");
		private final Setting.Num custom = num("custom", "Custom time", 6000, 0, 23900, 100, "");

		public TimeChanger() {
			super("time", "Time Changer", "Pick the time of day you see. Only you see it.", Category.VISUAL, Items.DAYLIGHT_DETECTOR, false);
			custom.when(() -> preset.is(4));
		}

		public long time(long real) {
			if (!enabled()) return real;
			long t = switch (preset.get()) {
				case 0 -> 23200;
				case 1 -> 6000;
				case 2 -> 12400;
				case 3 -> 18000;
				default -> custom.i();
			};
			return real - Math.floorMod(real, 24000L) + t;
		}
	}

	public static final class WeatherChanger extends Module {
		private final Setting.Choice weather = choice("weather", "Weather", 0, "Clear", "Rain", "Thunder");

		public WeatherChanger() { super("weather", "Weather Changer", "Pick the weather you see. Clear also saves FPS in rain.", Category.VISUAL, Items.WATER_BUCKET, false); }

		public float rain(float real) { return enabled() ? weather.is(0) ? 0 : 1 : real; }

		public float thunder(float real) { return enabled() ? weather.is(2) ? 1 : 0 : real; }
	}

	public static final class FovChanger extends Module {
		private final Setting.Num sprint = num("sprint", "FOV change from sprinting and effects", 0, 0, 100, 5, "%");

		public FovChanger() { super("fov", "FOV Changer", "Stops sprinting, speed and bows from changing your view.", Category.VISUAL, Items.ENDER_PEARL, false); }

		public float modifier(float real) { return enabled() ? 1 + (real - 1) * sprint.f() / 100 : real; }
	}

	public static final class NoHurtCam extends Module {

		public NoHurtCam() { super("hurtcam", "No Hurt Cam", "Removes the camera shake when you take damage.", Category.VISUAL, Items.FERMENTED_SPIDER_EYE, false); }
	}

	public static final class ScoreboardMod extends Module {
		public final Setting.Bool hide = bool("hide", "Hide the scoreboard", false);
		public final Setting.Bool numbers = bool("numbers", "Show red numbers", false);
		public final Setting.Num size = num("size", "Size", 1, 0.5, 1.5, 0.05, "x");
		public final Setting.Num offset = num("offset", "Move up / down", 0, -120, 120, 2, "");

		public ScoreboardMod() { super("scoreboard", "Scoreboard", "Resize, move or hide the scoreboard and its numbers.", Category.VISUAL, Items.OAK_SIGN, false); }
	}

	public static final class BossBar extends Module {
		public final Setting.Bool hide = bool("hide", "Hide boss bars", false);
		public final Setting.Num size = num("size", "Size", 0.8, 0.4, 1.5, 0.05, "x");
		public final Setting.Num offset = num("offset", "Move down", 0, 0, 150, 2, "");

		public BossBar() { super("bossbar", "Boss Bar", "Resize, move or hide boss bars.", Category.VISUAL, Items.DRAGON_HEAD, false); }
	}

	public static final class TabEditor extends Module {
		public TabEditor() { super("tab", "Tab Ping", "Shows ping as a number in the player list.", Category.VISUAL, Items.WRITABLE_BOOK, true); }

		public static int colour(int ping) {
			return ping < 0 ? 0xFF9AA1AD : ping < 80 ? 0xFF22C55E : ping < 160 ? 0xFFFACC15 : ping < 300 ? 0xFFF59E0B : 0xFFEF4444;
		}
	}

	public static final class CleanView extends Module {
		public final Setting.Bool overlays = bool("overlays", "Hide pumpkin and frost overlays", true);
		public final Setting.Bool vignette = bool("vignette", "Hide dark screen edges", true);

		public CleanView() { super("cleanview", "Clean View", "Hides overlays that cover the screen.", Category.VISUAL, Items.CARVED_PUMPKIN, false); }
	}

	public static final class WaypointsMod extends Module {
		private static final int[] COLOURS = {0xFF8B5CF6, 0xFFEC4899, 0xFFF59E0B, 0xFF22C55E, 0xFF3B82F6, 0xFFEF4444};
		private final KeyMapping add = Platform.key("waypoint", InputConstants.KEY_B);
		private final Setting.Num distance = num("distance", "Show within", 5000, 100, 10000, 100, " blocks");
		private final Setting.Bool beside = bool("names", "Always show names", true);

		public WaypointsMod() {
			super("waypoints", "Waypoints", "Mark places and see them through the world with their distance.", Category.UTILITY, Items.LODESTONE, true);
			keys.add(add);
			action("manage", "Your waypoints in this world", "Open list", () -> Platform.setScreen(new WaypointsScreen(Platform.screen())));
		}

		public static String world() {
			ServerData s = mc.getCurrentServer();
			if (s != null) return "server:" + s.ip;
			return mc.getSingleplayerServer() == null ? "unknown" : "world:" + mc.getSingleplayerServer().getWorldData().getLevelName();
		}

		public static String dimension() {
			return mc.level.dimension().identifier().toString();
		}

		public static Waypoints.Point addHere() {
			Waypoints.Point p = new Waypoints.Point();
			p.world = world();
			p.dimension = dimension();
			p.x = Math.floor(mc.player.getX()) + 0.5;
			p.y = mc.player.getY() + 1;
			p.z = Math.floor(mc.player.getZ()) + 0.5;
			int n = (int) Waypoints.ALL.stream().filter(w -> w.world.equals(p.world)).count() + 1;
			p.name = "Waypoint " + n;
			p.color = COLOURS[(n - 1) % COLOURS.length];
			Waypoints.ALL.add(p);
			com.epicstudios.epiclauncher.client.ClientConfig.changed();
			return p;
		}

		@Override public void tick() {
			while (add.consumeClick()) {
				Waypoints.Point p = addHere();
				Platform.actionBar("Waypoint added: " + p.name);
			}
		}

		public void draw(Gfx g) {
			if (Waypoints.ALL.isEmpty()) return;
			String world = world(), dim = dimension();
			var cam = Platform.camera();
			Vec3 pos = cam.position();
			double yaw = Math.toRadians(cam.yRot()), pitch = Math.toRadians(cam.xRot());
			double fx = -Math.sin(yaw) * Math.cos(pitch), fy = -Math.sin(pitch), fz = Math.cos(yaw) * Math.cos(pitch);
			for (Waypoints.Point p : Waypoints.ALL) {
				if (!p.world.equals(world) || !p.dimension.equals(dim)) continue;
				double dx = p.x - pos.x, dy = p.y - pos.y, dz = p.z - pos.z;
				double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
				if (dist > distance.get() || dx * fx + dy * fy + dz * fz <= 0.1) continue;
				// far points are projected from closer by, so they stay inside the view distance
				double k = dist > 100 ? 100 / dist : 1;
				Vec3 s = mc.gameRenderer.projectPointToScreen(new Vec3(pos.x + dx * k, pos.y + dy * k, pos.z + dz * k));
				if (Math.abs(s.x) > 1.1 || Math.abs(s.y) > 1.1) continue;
				float sx = (float) ((s.x + 1) / 2 * g.width()), sy = (float) ((1 - s.y) / 2 * g.height());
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
