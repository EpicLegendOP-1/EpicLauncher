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
import net.minecraft.entity.AbstractHorseEntity;
import net.minecraft.entity.player.ClientPlayerEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.s2c.play.*;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.sound.Sound;
import net.minecraft.sound.Sounds;
import net.minecraft.util.Hand;
import net.minecraft.world.biome.Biome;

/** Small things that are called differently in the other old versions; this one is for Minecraft 1.12. */
final class Old {
	private Old() {}

	/** Mods about things this version doesn't have: menu blur, the Darkness effect. */
	static final List<String> MISSING = Arrays.asList("upscaler", "noblur", "nodarkness");

	static final ItemStack EMPTY = ItemStack.EMPTY;

	/** Hotbar, armor and offhand, numbered like in the player's inventory. */
	static final int[] SLOTS = {0, 1, 2, 3, 4, 5, 6, 7, 8, 36, 37, 38, 39, 40};

	/** Packets a replay leaves out while it jumps: short-lived effects that would pile up. */
	static final Class<?>[] MOMENTARY = {ParticleS2CPacket.class, PlaySoundIdS2CPacket.class, PlaySoundNameS2CPacket.class, WorldEventS2CPacket.class, ExplosionS2CPacket.class, BlockBreakingProgressS2CPacket.class};

	private static MinecraftClient mc() { return MinecraftClient.getInstance(); }

	static int parts(net.minecraft.entity.player.PlayerEntity p) { return p.getDataTracker().get(com.epicstudios.epiclauncher.legacy.mixin.PartsAccessor.epic$parts()) & 255; }

	static net.minecraft.network.Packet<?> parts(net.minecraft.client.option.GameOptions o, int bits) {
		return new net.minecraft.network.packet.c2s.play.ClientSettingsC2SPacket(o.language, o.viewDistance, o.chatVisibilityType, o.chatColor, bits, o.field_13289);
	}

	/** The spark of a firework, for emotes: it glows, also at night. */
	private static final class Spark extends net.minecraft.client.particle.FireworksSparkParticle.Explosion {
		Spark(double x, double y, double z, int rgb, float size) {
			super(mc().world, x, y, z, 0, 0.03, 0, mc().particleManager);
			setColor((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f);
			scale(size * 0.9f);
			maxAge = 18;
			field_14950 = false; // no search for blocks in its way
		}
	}

	static void spark(double x, double y, double z, int rgb, float size) { mc().particleManager.method_12256(new Spark(x, y, z, rgb, size)); }

	static Entity vehicle(Entity e) { return e.getVehicle(); }

	static boolean ridden(Entity e) { return e.hasPassengers(); }

	static int count(ItemStack s) { return s == null || s.isEmpty() ? 0 : s.getCount(); }

	static ItemStack copy(ItemStack s) { return s.copy(); }

	static Object offhand(ClientPlayerEntity p) { return p.getOffHandStack(); }

	static boolean using(ClientPlayerEntity p) { return p.method_13061(); }

	static int useTicks(ClientPlayerEntity p) { return p.method_13066(); }

	static void use(ClientPlayerEntity p) {
		// the recording doesn't say which hand: a shield is used when the main hand can't be
		p.method_13050(p.getMainHandStack().getMaxUseTime() > 0 ? Hand.MAIN_HAND : Hand.OFF_HAND);
	}

	static void stopUsing(ClientPlayerEntity p) { p.method_13053(); }

	static void swing(ClientPlayerEntity p) { p.swingHand(Hand.MAIN_HAND); }

	static boolean gliding(ClientPlayerEntity p) { return p.method_13055(); }

	static float attackStrength(ClientPlayerEntity p) { return p.method_13275(0); }

	static float cooldown(ClientPlayerEntity p, ItemStack s) { return p.getItemCooldownManager().getCooldownProgress(s.getItem(), 0); }

	static StatusEffect effect(StatusEffectInstance e) { return e.getStatusEffect(); }

	static String name(Biome b) { return b.getName(); }

	/** The jump strength of a horse, or -1 for anything else. */
	static double jump(Entity e) { return e instanceof AbstractHorseEntity ? ((AbstractHorseEntity) e).method_13999() : -1; }

	static int fuse(TntEntity e) { return e.getRemainingFuse(); }

	static void sound(String name, float pitch) {
		Sound s = name.equals("click") ? Sounds.UI_BUTTON_CLICK : name.equals("ping") ? Sounds.ENTITY_EXPERIENCE_ORB_PICKUP : name.equals("hit") ? Sounds.ENTITY_ARROW_HIT_PLAYER : Sounds.BLOCK_NOTE_PLING;
		mc().getSoundManager().play(PositionedSoundInstance.method_12521(s, pitch));
	}

	/** The name of a sound here: these versions changed them all. */
	static String soundName(String since19, String before) { return since19; }

	/** See Game.starHold. */
	static double[] starHold() { return new double[] {-1, 9, -5, 0, -1, 0, 0, 0, -1, 0.55}; }

	/** See Game.swordHold. */
	static double[] swordHold() { return new double[] {-1, 8.5, -0.3, 0.1736}; }

	static void clearChat() { mc().inGameHud.getChatHud().clear(true); }

	static void clearToasts() { mc().method_14462().method_14489(); }

	static void chunkBorders(boolean on) { if (mc().debugRenderer.toggleChunkBorders() != on) mc().debugRenderer.toggleChunkBorders(); }

	static void drawItem(ItemStack s, int x, int y) { mc().getItemRenderer().method_12461(s, x, y); }

	/** Every thread that builds a chunk holds one of the desks. */
	static boolean chunksIdle(ChunkBuilderAccessor b) { return b.epic$buffers().size() >= b.epic$desks(); }

	// ---- the own world, open to others ----

	/** Opens it on a free port. Friends get no commands. */
	static void openLan(IntegratedServer s) { s.openToLAN(s.method_3026(), false); }

	static ServerPlayerEntity player(IntegratedServer s, UUID id) {
		return s.getPlayerManager().getPlayer(id);
	}

	static void onServer(IntegratedServer s, Runnable r) { s.submit(r); }
}
