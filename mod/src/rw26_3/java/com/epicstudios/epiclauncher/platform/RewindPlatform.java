package com.epicstudios.epiclauncher.platform;

import com.epicstudios.epiclauncher.client.rewind.Rewind;
import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.Blaze3D;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientRegistryLayer;
import net.minecraft.client.multiplayer.CommonListenerCookie;
import net.minecraft.client.multiplayer.LevelLoadTracker;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.telemetry.TelemetryEventSender;
import net.minecraft.client.telemetry.WorldSessionTelemetryManager;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.ServerLinks;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.flag.FeatureFlags;

/** The parts of Epic Rewind that differ between Minecraft versions. */
public final class RewindPlatform {
	private RewindPlatform() {}

	private static final Minecraft mc = Minecraft.getInstance();

	/** True while the key is pressed, also when a screen is open. */
	public static boolean held(KeyMapping key) {
		InputConstants.Key k = InputConstants.getKey(key.saveString());
		return k.getType() != InputConstants.Type.MOUSE && k != InputConstants.UNKNOWN && InputConstants.isKeyDown(k.getValue());
	}

	public static void openFolder(Path folder) {
		Blaze3D.openPath(folder);
	}

	/** The login data a replay starts from. Telemetry is off, because nobody is really playing. */
	public static CommonListenerCookie cookie(GameProfile profile, Screen parent) {
		return new CommonListenerCookie(new LevelLoadTracker(), profile,
			new WorldSessionTelemetryManager(TelemetryEventSender.DISABLED, false, null, null, UUID.randomUUID()),
			ClientRegistryLayer.createRegistryAccess().compositeAccess(), FeatureFlags.DEFAULT_FLAGS, null, null, parent,
			new HashMap<>(), null, Map.of(), ServerLinks.EMPTY, new HashMap<>(), true);
	}

	/** How far the arm swing is, or 0 while the arm is still. */
	public static float swing(LocalPlayer p) {
		return p.isSwinging() ? p.getSwingAnimation(1) + 0.01f : 0;
	}

	public static boolean swingsOffhand(LocalPlayer p) {
		return p.getCurrentSwing() != null && p.getCurrentSwing().hand() == InteractionHand.OFF_HAND;
	}

	public static void startSwing(LocalPlayer p, InteractionHand hand) {
		p.swing(hand, p.getItemInHand(hand).getAttackAnimation(), false);
	}

	/** Draws one frame without showing it on the window and hands over the picture, unless "done" is null. */
	public static void renderFrame(DeltaTracker time, Rewind.Done done) {
		try (Gizmos.TemporaryCollection g = mc.levelExtractor.collectPerFrameMainThreadGizmos()) {
			mc.level.update();
			mc.gameRenderer.update(time);
			mc.gameRenderer.extract(time, true);
		}
		try (Gizmos.TemporaryCollection g = mc.levelRenderer.collectPerFrameRenderThreadGizmos()) {
			RenderSystem.executePendingTasks();
			mc.gameRenderer.render();
		}
		if (done != null) Readback.start(target().getColorTexture(), done);
		RenderSystem.getDevice().createCommandEncoder().submit();
		RenderSystem.getDynamicUniforms().reset();
		mc.levelRenderer.endFrame();
	}

	/** After a jump, messages from the skipped part would all look new. */
	public static void clearChat() {
		net.minecraft.client.Minecraft.getInstance().gui.hud.getChat().clearMessages(false);
	}

	/** A message only this player sees. */
	public static void tell(String text) {
		mc.gui.hud.getChat().addClientSystemMessage(Component.literal(text));
	}

	public static String graphicsCard() {
		return RenderSystem.getDevice().getDeviceInfo().name();
	}

	/** Pop-ups are part of playing, not of the replay. */
	public static void clearToasts() {
		net.minecraft.client.Minecraft.getInstance().gui.toastManager().clear();
	}

	/** Without this the game gets no typed letters. */
	public static void typing(Object owner, boolean on) {
		mc.textInputManager().onTextInputFocusChange(owner, on);
	}

	/** Hands over the pictures the graphics card has finished. */
	public static void pump() {
		RenderSystem.executePendingTasks();
		Readback.recycle();
	}

	public static void exportEnded() {
		Readback.end();
	}

	public static void preview(int[] argb, int width, int height) {
		Preview.upload(argb, width, height);
	}

	// ---- sounds, see GameSounds ----

	public static String soundId(net.minecraft.client.resources.sounds.SoundInstance s) {
		return s.getIdentifier().toString();
	}

	/** Picks one of the files of a sound. False when it has none. */
	public static boolean resolve(net.minecraft.client.resources.sounds.SoundInstance s) {
		if (s.getOrResolve(mc.getSoundManager()) == null) return false;
		return s.getSound() != net.minecraft.client.sounds.SoundManager.EMPTY_SOUND && s.getSound() != net.minecraft.client.sounds.SoundManager.INTENTIONALLY_EMPTY_SOUND;
	}

	public static void playSound(String event, net.minecraft.sounds.SoundSource category, float volume, float pitch, double x, double y, double z) {
		mc.getSoundManager().play(new net.minecraft.client.resources.sounds.SimpleSoundInstance(net.minecraft.resources.Identifier.parse(event), category, volume, pitch,
			net.minecraft.client.resources.sounds.SoundInstance.createUnseededRandom(), false, 0, net.minecraft.client.resources.sounds.SoundInstance.Attenuation.LINEAR, x, y, z, false));
	}

	/** False while parts of the visible world are still being built. */
	public static boolean worldReady() {
		return mc.levelRenderer.hasRenderedAllSections();
	}

	public static RenderTarget target() {
		return mc.gameRenderer.mainRenderTarget();
	}

	/** Changes the size everything is drawn at; the window itself keeps its size. */
	public static void renderSize(int width, int height) {
		mc.getWindow().setWidth(width);
		mc.getWindow().setHeight(height);
		mc.resizeGui();
	}
}
