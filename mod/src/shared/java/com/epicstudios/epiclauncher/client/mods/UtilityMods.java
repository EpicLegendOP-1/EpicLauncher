package com.epicstudios.epiclauncher.client.mods;

import com.epicstudios.epiclauncher.client.FastVideo;
import com.epicstudios.epiclauncher.client.Game;
import com.epicstudios.epiclauncher.client.Key;
import com.epicstudios.epiclauncher.client.Module;
import com.epicstudios.epiclauncher.client.Setting;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Utility and performance mods. */
public final class UtilityMods {
	private UtilityMods() {}

	public static final class ToggleSprint extends Module {
		private final Setting.Bool always = bool("sprint", "Always sprint", true);
		private final Key sneakKey = key("sneak", "Toggle sneak", Game.NONE);
		private boolean sneaking;

		public ToggleSprint() {
			super("sprint", "Toggle Sprint / Sneak", "Sprint without holding the key. Bind a key to toggle sneaking.", Category.UTILITY, "footprints", true);
		}

		@Override public void tick() {
			while (sneakKey.clicked()) {
				sneaking = !sneaking;
				if (!sneaking) Game.I.sneak().press(false);
			}
			if (Game.I.screen() != null) return;
			if (always.on() && Game.I.forward().down() && !Game.I.sprinting()) Game.I.sprint().press(true);
			if (sneaking) Game.I.sneak().press(true);
		}

		@Override public void onDisable() {
			if (sneaking) Game.I.sneak().press(false);
			sneaking = false;
		}
	}

	public static final class Chat extends Module {
		private static final DateTimeFormatter T24 = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT), T12 = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH);
		private final Setting.Bool stamps = bool("timestamps", "Timestamps", true);
		private final Setting.Choice format = choice("format", "Time format", 0, "24 hour", "12 hour");
		private final Setting.Bool spam = bool("spam", "Hide repeated messages", false);
		private String last = "";

		public Chat() { super("chat", "Chat", "Timestamps and a filter for repeated messages.", Category.UTILITY, "message-square-text", false); }

		/** True when the message is the same as the one before it. */
		public boolean repeated(String s) {
			if (!enabled() || !spam.on()) return false;
			boolean same = s.equals(last) && !s.trim().isEmpty();
			last = s;
			return same;
		}

		/** The time to put in front of a message, or null. */
		public String stamp() {
			return enabled() && stamps.on() ? "[" + LocalTime.now().format(format.is(0) ? T24 : T12) + "] " : null;
		}
	}

	/** Skips work the player won't miss: far-away small entities, extra particles, ambient block effects. */
	public static final class FpsBoost extends Module {
		private final Setting.Num particles = num("particles", "Particles shown", 60, 0, 100, 5, "%");
		private final Setting.Num items = num("items", "Dropped items within", 32, 8, 128, 4, " blocks");
		private final Setting.Num decorations = num("decorations", "Frames and armor stands within", 32, 8, 128, 4, " blocks");
		private final Setting.Num mobs = num("mobs", "Mobs and animals within", 64, 16, 160, 8, " blocks");
		public final Setting.Bool ambient = bool("ambient", "Skip small ambient block effects", false);
		public final Setting.Bool hud = Game.I.supports("fasthud") ? bool("hud", "Update the HUD 60 times a second", true) : null;
		public final Setting.Num detail = Game.I.supports("fasthud") ? num("detail", "Item edges and shine within", FastVideo.smallPc() ? FastVideo.DETAIL : 16, 8, 128, 4, " blocks") : null;
		private int seed;

		public FpsBoost() {
			super("boost", "FPS Boost", "Skips far small entities and extra particles. Players are never hidden.", Category.PERFORMANCE, "rocket", true);
			action("lowend", "Best video settings for slow PCs", "Apply", FastVideo::faster);
		}

		public boolean dropParticle() {
			if (Emotes.drawing || !enabled() || particles.i() >= 100) return false;
			// cheap repeating pattern instead of a random number; kept in 0..99 so it never overflows negative
			seed += 61;
			if (seed >= 100) seed -= 100;
			return seed >= particles.i();
		}

		public static final int ITEM = 1, DECORATION = 2, MOB = 3;

		/** True when something of this kind is far enough away to skip drawing it. */
		public boolean skip(int kind, double dx, double dy, double dz) {
			double max = kind == ITEM ? items.get() : kind == DECORATION ? decorations.get() : mobs.get();
			return dx * dx + dy * dy + dz * dz > max * max;
		}
	}

	public static final class DynamicFps extends Module {
		private final Setting.Num background = num("background", "FPS when you tab out", 15, 1, 60, 1, "");

		public DynamicFps() { super("dynamicfps", "Dynamic FPS", "Lowers FPS while the game is in the background, so your PC stays fast.", Category.PERFORMANCE, "app-window", true); }

		public int limit(int real) {
			return enabled() && !Game.I.windowActive() ? Math.min(real, background.i()) : real;
		}
	}
}
