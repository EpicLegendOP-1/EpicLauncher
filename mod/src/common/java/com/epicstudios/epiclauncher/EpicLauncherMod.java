package com.epicstudios.epiclauncher;

import com.epicstudios.epiclauncher.client.EpicClient;
import com.epicstudios.epiclauncher.client.Game;
import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.Stats;
import com.epicstudios.epiclauncher.client.rewind.Exporter;
import com.epicstudios.epiclauncher.client.rewind.ModernRewind;
import com.epicstudios.epiclauncher.client.rewind.Replay;
import com.epicstudios.epiclauncher.client.rewind.ReplayTimer;
import com.epicstudios.epiclauncher.client.rewind.Rewind;
import com.epicstudios.epiclauncher.client.rewind.RewindListPage;
import com.epicstudios.epiclauncher.client.ui.EpicMenu;
import com.epicstudios.epiclauncher.lock.Lock;
import com.epicstudios.epiclauncher.platform.Api;
import com.epicstudios.epiclauncher.platform.ModernGame;
import com.epicstudios.epiclauncher.platform.Platform;
import com.epicstudios.epiclauncher.ui.AccountScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.phys.EntityHitResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class EpicLauncherMod implements ClientModInitializer {
	public static final String ID = "epiclauncher";
	public static final Logger LOG = LoggerFactory.getLogger("Epic Client");

	@Override
	public void onInitializeClient() {
		if (!Lock.open()) {
			locked();
			return;
		}
		Game.I = new ModernGame();
		Rewind.I = new ModernRewind();
		EpicClient.init();
		events();
		Platform.registerHud(g -> {
			EpicClient.drawHud(g);
			Decor.hud(g);
		});
		ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			if (screen instanceof TitleScreen && TitleMenu.light()) {
				TitleMenu.open(mc, screen, w, h);
			} else if (screen instanceof TitleScreen) {
				Platform.decorate(screen, Decor::titleBackground, Decor::titleForeground);
				addAccountButton(mc, screen);
				Platform.addWidget(screen, Button.builder(Component.literal("Epic Rewind"), b -> Game.I.show(new RewindListPage(screen)))
					.bounds(6, 30, 76, 20).tooltip(Tooltip.create(Component.literal("Watch, edit and export your recordings"))).build());
				Platform.addWidget(screen, Button.builder(Component.literal("Epic Client"), b -> Game.I.show(new EpicMenu(screen)))
					.bounds(6, 54, 76, 20).tooltip(Tooltip.create(Component.literal("Mods, HUD and appearance"))).build());
			} else if (screen instanceof JoinMultiplayerScreen) {
				addAccountButton(mc, screen);
			}
		});
		LOG.info("Epic Client loaded with {} mods", Modules.ALL.size());
	}

	/** Another launcher started the game: nothing but a way to get Epic Client. */
	private static void locked() {
		LOG.info("Epic Client is off because another launcher started the game. Get it from {}", Lock.SITE);
		ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			if (screen instanceof TitleScreen) Platform.addWidget(screen, Button.builder(Component.literal(Lock.DOWNLOAD), b -> Lock.download())
				.bounds(6, 6, mc.font.width(Lock.DOWNLOAD) + 16, 20).tooltip(Tooltip.create(Component.literal(Lock.WHY))).build());
		});
	}

	private static void events() {
		ClientTickEvents.START_CLIENT_TICK.register(mc -> {
			if (Replay.active() != null) Replay.active().beginTick();
		});
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			if (Replay.active() != null) Replay.active().endTick();
			EpicClient.tick();
		});
		ClientLifecycleEvents.CLIENT_STARTED.register(mc -> Exporter.timer((ReplayTimer) Api.timer()));
		ClientPlayConnectionEvents.JOIN.register((handler, sender, mc) -> EpicClient.joined());
		AttackEntityCallback.EVENT.register((player, level, hand, target, hit) -> {
			Minecraft mc = Minecraft.getInstance();
			if (player == mc.player && Replay.active() == null) {
				Stats.hit();
				if (mc.hitResult instanceof EntityHitResult r) {
					Stats.lastReach = r.getLocation().distanceTo(player.getEyePosition());
					Stats.lastReachMs = System.currentTimeMillis();
				}
			}
			return InteractionResult.PASS;
		});
	}

	private static void addAccountButton(Minecraft mc, Screen screen) {
		String name = mc.getUser().getName();
		Component label = Component.literal("\u263A " + name);
		int w = Math.min(150, mc.font.width(label) + 16);
		Button b = Button.builder(label, btn -> Platform.setScreen(new AccountScreen(screen)))
			.bounds(6, 6, w, 20)
			.tooltip(Tooltip.create(Component.literal("Switch account (Microsoft or local)")))
			.build();
		Platform.addWidget(screen, b);
	}
}
