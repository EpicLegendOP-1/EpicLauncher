package com.epicstudios.epiclauncher.legacy;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.item.ItemRenderer;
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

/** Small things that are called differently in the other old versions; this one is for Minecraft 1.7.10. */
public final class Old {
	private Old() {}

	/** Mods about things this version doesn't have: shields, elytras, item cooldowns, menu blur... */
	static final List<String> MISSING = Arrays.asList("upscaler", "lowshield", "shieldfix", "cooldown", "cooldowns", "flight", "noblur", "nodarkness", "chunkborders", "shadows");

	static final ItemStack EMPTY = null;

	/** Hotbar and armor, numbered like in the player's inventory. */
	static final int[] SLOTS = {0, 1, 2, 3, 4, 5, 6, 7, 8, 36, 37, 38, 39};

	/** Packets a replay leaves out while it jumps: short-lived effects that would pile up. */
	static final Class<?>[] MOMENTARY = {ParticleS2CPacket.class, PlaySoundIdS2CPacket.class, WorldEventS2CPacket.class, ExplosionS2CPacket.class, BlockBreakingProgressS2CPacket.class};

	private static MinecraftClient mc() { return MinecraftClient.getInstance(); }

	/** Looks like the spark of a firework, for emotes: it glows, also at night. */
	private static final class Spark extends net.minecraft.client.particle.Particle {
		Spark(double x, double y, double z, int rgb, float size) {
			super(mc().world, x, y, z);
			velocityX = velocityZ = 0;
			velocityY = 0.03;
			setColor((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f);
			scale(size * 0.7f);
			maxAge = 18;
			setMiscTexture(167);
		}

		@Override public void tick() {
			prevX = x;
			prevY = y;
			prevZ = z;
			if (age++ >= maxAge) {
				remove();
				return;
			}
			if (age > maxAge / 2) setColorAlpha(1 - (age - maxAge / 2f) / maxAge);
			setMiscTexture(160 + Math.max(0, 7 - age * 8 / maxAge));
			velocityY = (velocityY - 0.004) * 0.91;
			updatePosition(x, y + velocityY, z);
		}

		@Override public int getLightmapCoordinates(float delta) { return 0xF000F0; }

		@Override public float getBrightnessAtEyes(float delta) { return 1; }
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

	static void clearChat() { mc().inGameHud.getChatHud().clear(); }

	static void clearToasts() { mc().notification.reset(); }

	static void chunkBorders(boolean on) {}

	static void drawItem(ItemStack s, int x, int y) { ITEMS.method_6920(mc().textRenderer, mc().getTextureManager(), s, x, y); }

	private static final ItemRenderer ITEMS = new ItemRenderer();

	static void drawItemBar(ItemStack s, int x, int y) { ITEMS.method_1549(mc().textRenderer, mc().getTextureManager(), s, x, y); }

	/** A block position as one number, in the same way as newer versions do it. */
	public static long pos(int x, int y, int z) { return (x & 0x3FFFFFFL) << 38 | (y & 0xFFFL) << 26 | z & 0x3FFFFFFL; }

	static int[] pos(long p) { return new int[] {(int) (p >> 38), (int) (p << 26 >> 52), (int) (p << 38 >> 38)}; }

	// ---- the own world, open to others ----

	/** Opens it on a free port. Friends get no commands. */
	static void openLan(IntegratedServer s) { s.openToLAN(s.method_3026(), false); }

	static ServerPlayerEntity player(IntegratedServer s, UUID id) {
		for (Object p : s.getPlayerManager().players) if (((ServerPlayerEntity) p).getUuid().equals(id)) return (ServerPlayerEntity) p;
		return null;
	}

	/** This version has no way to run something on the server, and none of our uses needs it. */
	static void onServer(IntegratedServer s, Runnable r) { r.run(); }
}
