package com.epicstudios.epiclauncher.platform;

import com.epicstudios.epiclauncher.Gfx;
import com.mojang.authlib.minecraft.UserApiService;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.Camera;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.GraphicsStatus;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.Level;

/** Version-specific hooks for Minecraft 1.21 and 1.21.1. */
public final class Platform {
	private Platform() {}

	public static void registerHud(Consumer<Gfx> draw) {
		HudRenderCallback.EVENT.register((g, delta) -> draw.accept(new GfxImpl(g)));
	}

	/** This version has no moment between the panorama and the buttons, so "background" is not used. */
	public static void decorate(Screen screen, Consumer<Gfx> background, Consumer<Gfx> foreground) {
		ScreenEvents.afterRender(screen).register((s, g, mx, my, d) -> foreground.accept(new GfxImpl(g)));
	}

	/** True while Minecraft's loading screen covers everything. */
	public static boolean loading() {
		return Minecraft.getInstance().getOverlay() != null;
	}

	/** Here it closes on its own. */
	public static void tickLoading() {}

	public static Screen screen() {
		return Minecraft.getInstance().screen;
	}

	public static void setScreen(Screen screen) {
		Minecraft.getInstance().setScreen(screen);
	}

	public static boolean hudHidden() {
		return Minecraft.getInstance().options.hideGui;
	}

	public static void addWidget(Screen screen, AbstractWidget widget) {
		Screens.getButtons(screen).add(widget);
	}

	/** The buttons that can be seen. */
	public static List<AbstractWidget> widgets(Screen screen) {
		return Screens.getButtons(screen).stream().filter(w -> w.visible).toList();
	}

	/** 0 left, 1 right, 2 middle, in every version. */
	public static int button(int game) {
		return game;
	}

	public static UserApiService createUserApiService(Minecraft mc, String token) {
		return Auth.create(mc, token);
	}

	/** Registers a key in the "Epic Client" group of Minecraft's controls screen. */
	public static KeyMapping key(String id, int key) {
		return KeyBindingHelper.registerKeyBinding(new KeyMapping("key.epiclauncher." + id, key, "key.category.epiclauncher.client"));
	}

	/** The key for a mouse button: 0 left, 1 right, 2 middle, 3 and up the side buttons. */
	public static InputConstants.Key mouseKey(int button) {
		return InputConstants.Type.MOUSE.getOrCreate(button);
	}

	public static Camera camera() {
		return Minecraft.getInstance().gameRenderer.getMainCamera();
	}

	public static long dayTime(Level level) {
		return level.getDayTime();
	}

	public static void hitboxes(boolean on) {
		Minecraft.getInstance().getEntityRenderDispatcher().setRenderHitBoxes(on);
	}

	public static void chunkBorders(boolean on) {
		// there is only a switch, which tells the new state
		if (Minecraft.getInstance().debugRenderer.switchRenderChunkborder() != on) Minecraft.getInstance().debugRenderer.switchRenderChunkborder();
	}

	public static void actionBar(String text) {
		Minecraft mc = Minecraft.getInstance();
		mc.gui.setOverlayMessage(Component.literal(text), false);
	}

	public static boolean vulkan() { return false; }

	public static void preferOpenGl() {}

	public static boolean smoothTextures() { return false; }

	/** Every piece of the text that has a style of its own, from left to right. */
	public static void parts(Component text, BiConsumer<Style, String> each) {
		text.visit((style, s) -> {
			each.accept(style, s);
			return Optional.empty();
		}, Style.EMPTY);
	}

	public static void lowEndGraphics() {
		Options o = Minecraft.getInstance().options;
		o.graphicsMode().set(GraphicsStatus.FAST);
		o.cloudStatus().set(CloudStatus.OFF);
	}

	public static void sound(SoundEvent s, float pitch, float volume) {
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(s, pitch, volume));
	}

	public static void clickSound() {
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.25f, 0.18f));
	}

	/** Items can always be made here; 26.1 and newer need a world first. */
	public static boolean ready(net.minecraft.world.item.Item item) { return true; }
}
