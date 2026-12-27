package com.epicstudios.epiclauncher.platform;

import com.epicstudios.epiclauncher.Gfx;
import com.mojang.authlib.minecraft.UserApiService;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.Camera;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.GraphicsPreset;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.PreferredGraphicsApi;
import net.minecraft.client.TextureFilteringMethod;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.debug.DebugScreenEntries;
import net.minecraft.client.gui.components.debug.DebugScreenEntryStatus;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.Level;

/** Version-specific hooks for Minecraft 26.x. */
public final class Platform {
	private Platform() {}

	public static void registerHud(Consumer<Gfx> draw) {
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("epiclauncher", "watermark"), g -> draw.accept(new GfxImpl(g)));
	}

	public static void decorate(Screen screen, Consumer<Gfx> background, Consumer<Gfx> foreground) {
		ScreenEvents.afterBackground(screen).register((s, g) -> background.accept(new GfxImpl(g)));
		ScreenEvents.afterExtract(screen).register((s, g) -> foreground.accept(new GfxImpl(g)));
	}

	/** True while Minecraft's loading screen covers everything. */
	public static boolean loading() {
		return Minecraft.getInstance().gui.overlay() != null;
	}

	public static void tickLoading() {
		if (loading()) Minecraft.getInstance().gui.overlay().tick();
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

	/** The buttons that can be seen. */
	public static List<AbstractWidget> widgets(Screen screen) {
		return Screens.getWidgets(screen).stream().filter(w -> w.isVisible()).toList();
	}

	/** 0 left, 1 right, 2 middle, in every version. */
	public static int button(int game) {
		return EpicScreen.plainButton(game);
	}

	public static UserApiService createUserApiService(Minecraft mc, String token) {
		return Auth.create(mc, token);
	}

	private static KeyMapping.Category category;

	/** Registers a key in the "Epic Client" group of Minecraft's controls screen. */
	public static KeyMapping key(String id, int key) {
		if (category == null) category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("epiclauncher", "client"));
		return KeyMappingHelper.registerKeyMapping(new KeyMapping("key.epiclauncher." + id, key, category));
	}

	/** The key for a mouse button: 0 left, 1 right, 2 middle, 3 and up the side buttons. */
	public static InputConstants.Key mouseKey(int button) {
		return InputConstants.Type.MOUSE.getOrCreate(EpicScreen.gameButton(button));
	}

	public static Camera camera() {
		return Minecraft.getInstance().gameRenderer.mainCamera();
	}

	public static long dayTime(Level level) {
		return level.getOverworldClockTime();
	}

	public static void hitboxes(boolean on) {
		Minecraft.getInstance().debugEntries.setStatus(DebugScreenEntries.ENTITY_HITBOXES, on ? DebugScreenEntryStatus.ALWAYS_ON : DebugScreenEntryStatus.NEVER);
	}

	public static void chunkBorders(boolean on) {
		Minecraft.getInstance().debugEntries.setStatus(DebugScreenEntries.CHUNK_BORDERS, on ? DebugScreenEntryStatus.ALWAYS_ON : DebugScreenEntryStatus.NEVER);
	}

	public static void actionBar(String text) {
		Minecraft mc = Minecraft.getInstance();
		mc.gui.hud.setOverlayMessage(Component.literal(text), false);
	}

	/** Whether Vulkan draws the game, and not OpenGL. */
	public static boolean vulkan() {
		return RenderSystem.getDevice().getDeviceInfo().backendName().equals("Vulkan");
	}

	/** Counts from the next start. */
	public static void preferOpenGl() {
		Minecraft.getInstance().options.preferredGraphicsBackend().set(PreferredGraphicsApi.OPENGL);
	}

	/** Whether far textures are smoothed, which is a lot of work for the graphics card. */
	public static boolean smoothTextures() {
		return Minecraft.getInstance().options.textureFiltering().get() != TextureFilteringMethod.NONE;
	}

	/** Every piece of the text that has a style of its own, from left to right. */
	public static void parts(Component text, BiConsumer<Style, String> each) {
		text.visitWithoutResult((style, s) -> {
			each.accept(style, s);
			return Optional.empty();
		}, Style.EMPTY);
	}

	public static void lowEndGraphics() {
		Options o = Minecraft.getInstance().options;
		o.applyGraphicsPreset(GraphicsPreset.FAST);
		o.cloudStatus().set(CloudStatus.OFF);
	}

	public static void sound(SoundEvent s, float pitch, float volume) {
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(s), pitch, volume));
	}

	public static void clickSound() {
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.25f, 0.18f));
	}

	/** From 26.1 on, items only know their stack size, damage and so on once a world was open; before that, making a stack crashes. */
	public static boolean ready(net.minecraft.world.item.Item item) { return item.builtInRegistryHolder().areComponentsBound(); }
}
