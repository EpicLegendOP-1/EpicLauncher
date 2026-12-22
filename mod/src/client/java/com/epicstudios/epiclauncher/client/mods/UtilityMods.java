package com.epicstudios.epiclauncher.client.mods;

import com.epicstudios.epiclauncher.client.Module;
import com.epicstudios.epiclauncher.client.Setting;
import com.epicstudios.epiclauncher.platform.Platform;
import com.mojang.blaze3d.platform.InputConstants;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;

/** Utility and performance mods. */
public final class UtilityMods {
	private UtilityMods() {}

	public static final class ToggleSprint extends Module {
		private final Setting.Bool always = bool("sprint", "Always sprint", true);
		private final KeyMapping sneakKey = Platform.key("sneak", InputConstants.UNKNOWN.getValue());
		private boolean sneaking;

		public ToggleSprint() {
			super("sprint", "Toggle Sprint / Sneak", "Sprint without holding the key. Bind a key to toggle sneaking.", Category.UTILITY, Items.LEATHER_BOOTS, true);
			keys.add(sneakKey);
		}

		@Override public void tick() {
			while (sneakKey.consumeClick()) {
				sneaking = !sneaking;
				if (!sneaking) mc.options.keyShift.setDown(false);
			}
			if (Platform.screen() != null) return;
			if (always.on() && mc.options.keyUp.isDown() && !mc.player.isSprinting()) mc.options.keySprint.setDown(true);
			if (sneaking) mc.options.keyShift.setDown(true);
		}

		@Override public void onDisable() {
			if (sneaking) mc.options.keyShift.setDown(false);
			sneaking = false;
		}
	}

	public static final class Chat extends Module {
		private static final DateTimeFormatter T24 = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT), T12 = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH);
		private final Setting.Bool stamps = bool("timestamps", "Timestamps", true);
		private final Setting.Choice format = choice("format", "Time format", 0, "24 hour", "12 hour");
		private final Setting.Bool spam = bool("spam", "Hide repeated messages", false);
		private String last = "";

		public Chat() { super("chat", "Chat", "Timestamps and a filter for repeated messages.", Category.UTILITY, Items.PAPER, false); }

		/** True when the message is the same as the one before it. */
		public boolean repeated(Component c) {
			if (!enabled() || !spam.on()) return false;
			String s = c.getString();
			boolean same = s.equals(last) && !s.isBlank();
			last = s;
			return same;
		}

		public Component decorate(Component c) {
			if (!enabled() || !stamps.on()) return c;
			return Component.literal("[" + LocalTime.now().format(format.is(0) ? T24 : T12) + "] ").withStyle(ChatFormatting.DARK_GRAY)
				.append(Component.empty().withStyle(ChatFormatting.WHITE).append(c));
		}
	}

	/** Skips work the player won't miss: far-away small entities, extra particles, ambient block effects. */
	public static final class FpsBoost extends Module {
		private final Setting.Num particles = num("particles", "Particles shown", 60, 0, 100, 5, "%");
		private final Setting.Num items = num("items", "Dropped items within", 32, 8, 128, 4, " blocks");
		private final Setting.Num decorations = num("decorations", "Frames and armor stands within", 32, 8, 128, 4, " blocks");
		private final Setting.Num mobs = num("mobs", "Mobs and animals within", 64, 16, 160, 8, " blocks");
		public final Setting.Bool ambient = bool("ambient", "Skip small ambient block effects", false);
		private int seed;

		public FpsBoost() {
			super("boost", "FPS Boost", "Skips far small entities and extra particles. Players are never hidden.", Category.PERFORMANCE, Items.FIREWORK_ROCKET, true);
			action("lowend", "Best video settings for slow PCs", "Apply", FpsBoost::applyLowEnd);
		}

		private static void applyLowEnd() {
			var o = mc.options;
			Platform.lowEndGraphics();
			o.renderDistance().set(Math.min(o.renderDistance().get(), 8));
			o.simulationDistance().set(Math.min(o.simulationDistance().get(), 6));
			o.entityDistanceScaling().set(0.5);
			o.entityShadows().set(false);
			o.mipmapLevels().set(Math.min(o.mipmapLevels().get(), 2));
			o.enableVsync().set(false);
			o.save();
		}

		public boolean dropParticle() {
			if (!enabled() || particles.i() >= 100) return false;
			// cheap repeating pattern instead of a random number
			seed += 61;
			return seed % 100 >= particles.i();
		}

		/** True when this entity is far enough away to skip drawing it. */
		public boolean skip(Entity e, double camX, double camY, double camZ) {
			if (!enabled() || e instanceof Player) return false;
			double max;
			if (e instanceof ItemEntity) max = items.get();
			else if (e instanceof ArmorStand || e instanceof HangingEntity) max = decorations.get();
			else if (e instanceof net.minecraft.world.entity.Mob m) {
				if (e.getBbWidth() > 2.5f || m.isVehicle()) return false; // big mobs and mounts stay visible
				max = mobs.get();
			} else return false;
			double dx = e.getX() - camX, dy = e.getY() - camY, dz = e.getZ() - camZ;
			return dx * dx + dy * dy + dz * dz > max * max;
		}
	}

	public static final class DynamicFps extends Module {
		private final Setting.Num background = num("background", "FPS when you tab out", 15, 1, 60, 1, "");

		public DynamicFps() { super("dynamicfps", "Dynamic FPS", "Lowers FPS while the game is in the background, so your PC stays fast.", Category.PERFORMANCE, Items.END_ROD, true); }

		public int limit(int real) {
			return enabled() && !mc.isWindowActive() ? Math.min(real, background.i()) : real;
		}
	}
}
