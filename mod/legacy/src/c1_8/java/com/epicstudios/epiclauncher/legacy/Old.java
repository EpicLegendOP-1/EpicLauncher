package com.epicstudios.epiclauncher.legacy;

import com.epicstudios.epiclauncher.legacy.mixin.ChunkBuilderAccessor;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.entity.Entity;
import net.minecraft.entity.TntEntity;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.passive.HorseBaseEntity;
import net.minecraft.entity.player.ClientPlayerEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.s2c.play.*;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.util.Identifier;
import net.minecraft.world.biome.Biome;

/** Small things that are called differently in the other old versions; this one is for Minecraft 1.8.9. */
final class Old {
	private Old() {}

	/** Mods about things this version doesn't have: shields, elytras, item cooldowns, menu blur... */
	static final List<String> MISSING = Arrays.asList("upscaler", "lowshield", "shieldfix", "cooldown", "cooldowns", "flight", "noblur", "nodarkness", "chunkborders");

	static final ItemStack EMPTY = null;

	/** Hotbar and armor, numbered like in the player's inventory. */
	static final int[] SLOTS = {0, 1, 2, 3, 4, 5, 6, 7, 8, 36, 37, 38, 39};

	/** Packets a replay leaves out while it jumps: short-lived effects that would pile up. */
	static final Class<?>[] MOMENTARY = {ParticleS2CPacket.class, PlaySoundIdS2CPacket.class, WorldEventS2CPacket.class, ExplosionS2CPacket.class, BlockBreakingProgressS2CPacket.class};

	private static MinecraftClient mc() { return MinecraftClient.getInstance(); }

	static int parts(net.minecraft.entity.player.PlayerEntity p) { return p.getDataTracker().getByte(10) & 255; }

	static net.minecraft.network.Packet<?> parts(net.minecraft.client.option.GameOptions o, int bits) {
		return new net.minecraft.network.packet.c2s.play.ClientSettingsC2SPacket(o.language, o.viewDistance, o.chatVisibilityType, o.chatColor, bits);
	}

	/** The spark of a firework, for emotes: it glows, also at night. */
	private static final class Spark extends net.minecraft.client.particle.FireworksSparkParticle.Explosion {
		Spark(double x, double y, double z, int rgb, float size) {
			super(mc().world, x, y, z, 0, 0.03, 0, mc().particleManager);
			setColor((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f);
			scale(size * 0.9f);
			maxAge = 18;
			noClip = true; // no search for blocks in its way
		}
	}

	static void spark(double x, double y, double z, int rgb, float size) { mc().particleManager.addParticle(new Spark(x, y, z, rgb, size)); }

	static Entity vehicle(Entity e) { return e.vehicle; }

	static boolean ridden(Entity e) { return e.rider != null; }

	static int count(ItemStack s) { return s == null ? 0 : s.count; }

	static ItemStack copy(ItemStack s) { return ItemStack.copyOf(s); }

	static Object offhand(ClientPlayerEntity p) { return null; }

	static boolean using(ClientPlayerEntity p) { return p.isUsingItem(); }

	static int useTicks(ClientPlayerEntity p) { return p.getItemUseTicks(); }

	static void use(ClientPlayerEntity p) {
		ItemStack hand = p.inventory.getMainHandStack();
		if (hand != null) p.setUseItem(hand, hand.getMaxUseTime());
	}

	static void stopUsing(ClientPlayerEntity p) { p.resetUseItem(); }

	static void swing(ClientPlayerEntity p) { p.swingHand(); }

	static boolean gliding(ClientPlayerEntity p) { return false; }

	static float attackStrength(ClientPlayerEntity p) { return 1; }

	static float cooldown(ClientPlayerEntity p, ItemStack s) { return 0; }

	static StatusEffect effect(StatusEffectInstance e) { return StatusEffect.STATUS_EFFECTS[e.getEffectId()]; }

	static String name(Biome b) { return b.name; }

	/** The jump strength of a horse, or -1 for anything else. */
	static double jump(Entity e) { return e instanceof HorseBaseEntity ? ((HorseBaseEntity) e).getJumpStrength() : -1; }

	static int fuse(TntEntity e) { return e.fuseTimer; }

	static void sound(String name, float pitch) {
		String s = name.equals("click") ? "gui.button.press" : name.equals("ping") ? "random.orb" : name.equals("hit") ? "random.successful_hit" : "note.pling";
		mc().getSoundManager().play(PositionedSoundInstance.master(new Identifier(s), pitch));
	}

	/** The name of a sound here: these versions changed them all. */
	static String soundName(String since19, String before) { return before; }

	/** See Game.starHold. */
	static double[] starHold() { return new double[] {-1, 8, -2, 0, 1, 0, 0, 0, -1, 0.55}; }

	/** See Game.swordHold. */
	static double[] swordHold() { return new double[] {-1, 7.25, 0.2, 0.1736}; }

	static void clearChat() { mc().inGameHud.getChatHud().clear(); }

	static void clearToasts() { mc().notification.reset(); }

	static void chunkBorders(boolean on) {}

	static void drawItem(ItemStack s, int x, int y) { mc().getItemRenderer().renderInGuiWithOverrides(s, x, y); }

	/** Every thread that builds a chunk holds one of the five desks. */
	static boolean chunksIdle(ChunkBuilderAccessor b) { return b.epic$buffers().size() >= 5; }

	// ---- the own world, open to others ----

	/** Opens it on a free port. Friends get no commands. */
	static void openLan(IntegratedServer s) { s.getPort(s.getDefaultGameMode(), false); }

	static ServerPlayerEntity player(IntegratedServer s, UUID id) {
		return s.getPlayerManager().getPlayer(id);
	}

	static void onServer(IntegratedServer s, Runnable r) { s.submit(r); }
}
