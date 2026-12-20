package com.epicstudios.epiclauncher.platform;

import com.epicstudios.epiclauncher.Gfx;
import com.mojang.authlib.minecraft.UserApiService;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.Identifier;

/** Version-specific hooks for Minecraft 26.2 - 26.3. */
public final class Platform {
	private Platform() {}

	public static void registerHud(Consumer<Gfx> draw) {
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("epiclauncher", "watermark"), (g, delta) -> draw.accept(new GfxImpl(g)));
	}

	public static void decorate(Screen screen, Consumer<Gfx> background, Consumer<Gfx> foreground) {
		ScreenEvents.afterBackground(screen).register((s, g, mx, my, d) -> background.accept(new GfxImpl(g)));
		ScreenEvents.afterExtract(screen).register((s, g, mx, my, d) -> foreground.accept(new GfxImpl(g)));
	}

	public static Screen screen() {
		return Minecraft.getInstance().gui.screen();
	}

	public static void setScreen(Screen screen) {
		Minecraft.getInstance().gui.setScreen(screen);
	}

	public static boolean hudHidden() {
		return Minecraft.getInstance().gui.hud.isHidden();
	}

	public static void addWidget(Screen screen, AbstractWidget widget) {
		Screens.getWidgets(screen).add(widget);
	}

	public static UserApiService createUserApiService(Minecraft mc, String token) {
		return Auth.create(mc, token);
	}
}
