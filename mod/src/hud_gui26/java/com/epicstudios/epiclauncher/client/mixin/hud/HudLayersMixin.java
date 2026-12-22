package com.epicstudios.epiclauncher.client.mixin.hud;

import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.mods.HudMods;
import com.epicstudios.epiclauncher.client.rewind.Replay;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.numbers.BlankFormat;
import net.minecraft.network.chat.numbers.NumberFormat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Crosshair, Clean View and Scoreboard mods. */
@Mixin(Gui.class)
public class HudLayersMixin {
	@Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
	private void epic$replayHud(CallbackInfo ci) {
		Replay r = Replay.active();
		if (r != null && r.hidesHud()) ci.cancel();
	}

	@Inject(method = "extractEffects", at = @At("HEAD"), cancellable = true)
	private void epic$effects(CallbackInfo ci) {
		if (HudMods.hidesVanillaEffects()) ci.cancel();
	}

	@Inject(method = "extractCrosshair", at = @At("HEAD"), cancellable = true)
	private void epic$crosshair(CallbackInfo ci) {
		if (Modules.CROSSHAIR.enabled()) ci.cancel();
	}

	@Inject(method = "extractTextureOverlay", at = @At("HEAD"), cancellable = true)
	private void epic$overlay(CallbackInfo ci) {
		if (Modules.CLEAN_VIEW.enabled() && Modules.CLEAN_VIEW.overlays.on()) ci.cancel();
	}

	@Inject(method = "extractVignette", at = @At("HEAD"), cancellable = true)
	private void epic$vignette(CallbackInfo ci) {
		if (Modules.CLEAN_VIEW.enabled() && Modules.CLEAN_VIEW.vignette.on()) ci.cancel();
	}

	@Inject(method = "displayScoreboardSidebar", at = @At("HEAD"), cancellable = true)
	private void epic$sidebar(CallbackInfo ci, @Local(argsOnly = true) GuiGraphicsExtractor g) {
		if (Modules.SCOREBOARD.enabled() && Modules.SCOREBOARD.hide.on()) {
			ci.cancel();
			return;
		}
		g.pose().pushMatrix();
		if (!Modules.SCOREBOARD.enabled()) return;
		// scales around the middle of the right edge
		float s = Modules.SCOREBOARD.size.f();
		g.pose().translate(g.guiWidth() * (1 - s), g.guiHeight() * (1 - s) / 2 + Modules.SCOREBOARD.offset.f());
		g.pose().scale(s, s);
	}

	@Inject(method = "displayScoreboardSidebar", at = @At("RETURN"))
	private void epic$sidebarEnd(CallbackInfo ci, @Local(argsOnly = true) GuiGraphicsExtractor g) {
		if (Modules.SCOREBOARD.enabled() && Modules.SCOREBOARD.hide.on()) return;
		g.pose().popMatrix();
	}

	@ModifyExpressionValue(method = "displayScoreboardSidebar", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/scores/Objective;numberFormatOrDefault(Lnet/minecraft/network/chat/numbers/NumberFormat;)Lnet/minecraft/network/chat/numbers/NumberFormat;"))
	private NumberFormat epic$numbers(NumberFormat format) {
		return Modules.SCOREBOARD.enabled() && !Modules.SCOREBOARD.numbers.on() ? BlankFormat.INSTANCE : format;
	}
}
