package com.epicstudios.epiclauncher;

import com.epicstudios.epiclauncher.client.EpicClient;
import com.epicstudios.epiclauncher.client.rewind.RewindListScreen;
import com.epicstudios.epiclauncher.client.ui.EpicMenu;
import com.epicstudios.epiclauncher.platform.Platform;
import com.epicstudios.epiclauncher.ui.AccountScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class EpicLauncherMod implements ClientModInitializer {
	public static final String ID = "epiclauncher";
	public static final Logger LOG = LoggerFactory.getLogger("Epic Launcher");

	@Override
	public void onInitializeClient() {
		EpicClient.init();
		Platform.registerHud(g -> {
			EpicClient.hud(g);
			Decor.hud(g);
		});
		ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			if (screen instanceof TitleScreen) {
				Platform.decorate(screen, Decor::titleBackground, Decor::titleForeground);
				addAccountButton(mc, screen);
				Platform.addWidget(screen, Button.builder(Component.literal("Epic Rewind"), b -> Platform.setScreen(new RewindListScreen(screen)))
					.bounds(6, 30, 76, 20).tooltip(Tooltip.create(Component.literal("Watch, edit and export your recordings"))).build());
				Platform.addWidget(screen, Button.builder(Component.literal("Epic Client"), b -> Platform.setScreen(new EpicMenu(screen)))
					.bounds(6, 54, 76, 20).tooltip(Tooltip.create(Component.literal("Mods, HUD and appearance"))).build());
			} else if (screen instanceof JoinMultiplayerScreen) {
				addAccountButton(mc, screen);
			}
		});
		LOG.info("Epic Launcher in-game UI loaded");
	}

	private static void addAccountButton(Minecraft mc, Screen screen) {
		String name = mc.getUser().getName();
		Component label = Component.literal("\u263A " + name);
		int w = Math.min(150, mc.font.width(label) + 16);
		Button b = Button.builder(label, btn -> Platform.setScreen(new AccountScreen(screen)))
			.bounds(6, 6, w, 20)
			.tooltip(Tooltip.create(Component.literal("Switch account (Microsoft or offline)")))
			.build();
		Platform.addWidget(screen, b);
	}
}
