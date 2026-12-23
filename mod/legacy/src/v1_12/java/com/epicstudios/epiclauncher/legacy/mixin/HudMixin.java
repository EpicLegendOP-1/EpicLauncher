package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.Watermark;
import com.epicstudios.epiclauncher.client.EpicClient;
import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.Style;
import com.epicstudios.epiclauncher.client.rewind.Exporter;
import com.epicstudios.epiclauncher.client.rewind.Rewind;
import com.epicstudios.epiclauncher.legacy.GfxImpl;
import com.epicstudios.epiclauncher.legacy.LegacyGame;
import com.epicstudios.epiclauncher.legacy.LegacyReplay;
import com.epicstudios.epiclauncher.legacy.Speed;
import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.util.Window;
import net.minecraft.scoreboard.ScoreboardObjective;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The client's HUD, and the mods that change Minecraft's own. */
@Mixin(InGameHud.class)
public class HudMixin {
	@Inject(method = "render(F)V", at = @At("HEAD"), cancellable = true)
	private void epic$replayHud(float delta, CallbackInfo ci) {
		LegacyReplay r = LegacyReplay.active();
		if (r == null || !r.hidesHud() && !Exporter.skipsWorld()) return;
		MinecraftClient.getInstance().gameRenderer.setupHudMatrixMode(); // screens need it too
		ci.cancel();
	}

	@Inject(method = "render(F)V", at = @At("TAIL"))
	private void epic$hud(float delta, CallbackInfo ci) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc.options.debugEnabled || mc.options.hudHidden) return;
		GlStateManager.clear(256); // the hotbar's items must not cover ours
		final GfxImpl g = new GfxImpl();
		EpicClient.drawHud(g);
		if (Style.WATERMARK.on() && !Rewind.playing() && !(mc.currentScreen instanceof ChatScreen)) Speed.hud(1, () -> Watermark.draw(g, 3, g.height() - 3, 0.85f));
		g.end();
	}

	@Inject(method = "method_12164", at = @At("HEAD"), cancellable = true)
	private void epic$crosshair(float delta, Window w, CallbackInfo ci) {
		if (Modules.CROSSHAIR.enabled()) ci.cancel();
	}

	@Inject(method = "renderPumpkinBlur", at = @At("HEAD"), cancellable = true)
	private void epic$pumpkin(CallbackInfo ci) {
		if (Modules.CLEAN_VIEW.enabled() && Modules.CLEAN_VIEW.overlays.on()) ci.cancel();
	}

	@Inject(method = "renderNausea", at = @At("HEAD"), cancellable = true)
	private void epic$nausea(CallbackInfo ci) {
		if (LegacyGame.distortion == 0) ci.cancel();
	}

	@Inject(method = "renderVignetteOverlay", at = @At("HEAD"), cancellable = true)
	private void epic$vignette(CallbackInfo ci) {
		if (!Modules.CLEAN_VIEW.enabled() || !Modules.CLEAN_VIEW.vignette.on()) return;
		GlStateManager.enableDepthTest();
		GlStateManager.blendFuncSeparate(770, 771, 1, 0);
		ci.cancel();
	}

	@Unique private boolean epic$board;

	@Inject(method = "renderScoreboardObjective", at = @At("HEAD"), cancellable = true)
	private void epic$sidebar(ScoreboardObjective o, Window w, CallbackInfo ci) {
		epic$board = Modules.SCOREBOARD.enabled();
		if (!epic$board) return;
		if (Modules.SCOREBOARD.hide.on()) {
			ci.cancel();
			return;
		}
		// scales around the middle of the right edge
		float s = Modules.SCOREBOARD.size.f();
		GlStateManager.pushMatrix();
		GlStateManager.translate(w.getWidth() * (1 - s), w.getHeight() * (1 - s) / 2 + Modules.SCOREBOARD.offset.f(), 0);
		GlStateManager.scale(s, s, 1);
	}

	@Inject(method = "renderScoreboardObjective", at = @At("RETURN"))
	private void epic$sidebarEnd(ScoreboardObjective o, Window w, CallbackInfo ci) {
		if (epic$board) GlStateManager.popMatrix();
	}

	/** The second text of every line is the red number. */
	@Redirect(method = "renderScoreboardObjective", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/font/TextRenderer;draw(Ljava/lang/String;III)I", ordinal = 1))
	private int epic$numbers(TextRenderer font, String s, int x, int y, int color) {
		return Modules.SCOREBOARD.enabled() && !Modules.SCOREBOARD.numbers.on() ? x : font.draw(s, x, y, color);
	}
}
