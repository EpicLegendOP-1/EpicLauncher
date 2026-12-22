package com.epicstudios.epiclauncher.client;

import com.epicstudios.epiclauncher.EpicLauncherMod;
import com.epicstudios.epiclauncher.Gfx;
import com.epicstudios.epiclauncher.Watermark;
import com.epicstudios.epiclauncher.client.rewind.Replay;
import com.epicstudios.epiclauncher.client.ui.EpicMenu;
import com.epicstudios.epiclauncher.platform.Platform;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/** Starts Epic Client: loads settings, registers keys, runs the mods and draws the HUD. */
public final class EpicClient {
	public static final KeyMapping MENU_KEY = Platform.key("menu", InputConstants.KEY_RSHIFT);
	private static int saveTimer;

	private EpicClient() {}

	public static void init() {
		ClientConfig.load();
		Watermark.nameB = " Client";
		ClientTickEvents.START_CLIENT_TICK.register(mc -> {
			if (Replay.active() != null) Replay.active().beginTick();
		});
		ClientTickEvents.END_CLIENT_TICK.register(EpicClient::tick);
		ClientPlayConnectionEvents.JOIN.register((handler, sender, mc) -> {
			Stats.joined();
			// the debug entries are not ready while mods load, so apply this once a world opens
			if (Modules.HITBOXES.enabled()) Modules.HITBOXES.onEnable();
		});
		AttackEntityCallback.EVENT.register((player, level, hand, target, hit) -> {
			Minecraft mc = Minecraft.getInstance();
			if (player == mc.player) {
				HitResult r = mc.hitResult;
				if (r instanceof EntityHitResult) {
					Stats.lastReach = r.getLocation().distanceTo(player.getEyePosition());
					Stats.lastReachMs = System.currentTimeMillis();
				}
			}
			return InteractionResult.PASS;
		});
		EpicLauncherMod.LOG.info("Epic Client loaded with {} mods", Modules.ALL.size());
	}

	/** The menu key also closes the menu, unless it is used for typing. */
	public static boolean isMenuKey(InputConstants.Key key) {
		return !MENU_KEY.isUnbound() && MENU_KEY.saveString().equals(key.getName());
	}

	private static void tick(Minecraft mc) {
		if (++saveTimer >= 20) {
			saveTimer = 0;
			ClientConfig.saveIfChanged();
		}
		if (Replay.active() != null) {
			Replay.active().endTick();
			return;
		}
		if (mc.level == null || mc.player == null) {
			Modules.FREELOOK.leaveWorld();
			return;
		}
		while (MENU_KEY.consumeClick()) Platform.setScreen(new EpicMenu(null));
		for (Module m : Modules.ALL) if (m.enabled()) m.tick();
	}

	public static void hud(Gfx g) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || Platform.hudHidden()) return;
		if (Platform.screen() instanceof com.epicstudios.epiclauncher.client.ui.HudEditor) return;
		if (Replay.active() != null) return; // replays show the plain game
		Modules.REWIND.drawDot(g);
		if (Modules.WAYPOINTS.enabled()) Modules.WAYPOINTS.draw(g);
		if (Modules.CROSSHAIR.enabled()) Modules.CROSSHAIR.draw(g);
		for (Module m : Modules.ALL) if (m instanceof HudModule h && m.enabled()) h.render(g, false);
	}
}
