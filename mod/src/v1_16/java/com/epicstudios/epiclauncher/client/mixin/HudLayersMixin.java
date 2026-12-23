package com.epicstudios.epiclauncher.client.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.mods.HudMods;
import com.epicstudios.epiclauncher.client.rewind.Replay;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.epicstudios.epiclauncher.Watermark;
import com.epicstudios.epiclauncher.client.EpicClient;
import com.epicstudios.epiclauncher.client.Game;
import com.epicstudios.epiclauncher.client.Style;
import com.epicstudios.epiclauncher.client.rewind.Rewind;
import com.epicstudios.epiclauncher.platform.GfxImpl;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.ChatScreen;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.gui.Gui;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Crosshair, Clean View and Scoreboard mods. */
@Mixin(Gui.class)
public class HudLayersMixin {
	@Inject(method = "render", at = @At("HEAD"), cancellable = true)
	private void epic$replayHud(CallbackInfo ci) {
		Replay r = Replay.active();
		if (r != null && r.hidesHud()) ci.cancel();
		RenderSystem.enableTexture(); // a shader look leaves it off, which made the hotbar white
	}

	@Inject(method = "renderEffects", at = @At("HEAD"), cancellable = true)
	private void epic$effects(CallbackInfo ci) {
		if (HudMods.hidesVanillaEffects()) ci.cancel();
	}

	@Inject(method = "renderCrosshair", at = @At("HEAD"), cancellable = true)
	private void epic$crosshair(CallbackInfo ci) {
		if (Modules.CROSSHAIR.enabled()) ci.cancel();
	}

	@Inject(method = "renderPumpkin", at = @At("HEAD"), cancellable = true)
	private void epic$overlay(CallbackInfo ci) {
		if (Modules.CLEAN_VIEW.enabled() && Modules.CLEAN_VIEW.overlays.on()) ci.cancel();
	}

	@Inject(method = "renderVignette", at = @At("HEAD"), cancellable = true)
	private void epic$vignette(CallbackInfo ci) {
		if (Modules.CLEAN_VIEW.enabled() && Modules.CLEAN_VIEW.vignette.on()) ci.cancel();
	}

	@Inject(method = "displayScoreboardSidebar", at = @At("HEAD"), cancellable = true)
	private void epic$sidebar(CallbackInfo ci, @Local(argsOnly = true) PoseStack pose) {
		if (Modules.SCOREBOARD.enabled() && Modules.SCOREBOARD.hide.on()) {
			ci.cancel();
			return;
		}
		pose.pushPose();
		if (!Modules.SCOREBOARD.enabled()) return;
		// scales around the middle of the right edge
		float s = Modules.SCOREBOARD.size.f();
		pose.translate(Minecraft.getInstance().getWindow().getGuiScaledWidth() * (1 - s), Minecraft.getInstance().getWindow().getGuiScaledHeight() * (1 - s) / 2 + Modules.SCOREBOARD.offset.f(), 0);
		pose.scale(s, s, 1);
	}

	@Inject(method = "displayScoreboardSidebar", at = @At("RETURN"))
	private void epic$sidebarEnd(CallbackInfo ci, @Local(argsOnly = true) PoseStack pose) {
		if (Modules.SCOREBOARD.enabled() && Modules.SCOREBOARD.hide.on()) return;
		pose.popPose();
	}

	/** The first plain text of every line is the red number. */
	@WrapOperation(method = "displayScoreboardSidebar", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Font;draw(Lcom/mojang/blaze3d/vertex/PoseStack;Ljava/lang/String;FFI)I"))
	private int epic$numbers(Font font, PoseStack pose, String text, float x, float y, int color, Operation<Integer> draw) {
		return Modules.SCOREBOARD.enabled() && !Modules.SCOREBOARD.numbers.on() ? 0 : draw.call(font, pose, text, x, y, color);
	}

	@Inject(method = "render", at = @At("TAIL"))
	private void epic$hud(CallbackInfo ci) {
		Minecraft mc = Minecraft.getInstance();
		RenderSystem.clear(256, Minecraft.ON_OSX); // the hotbar's items must not cover ours
		GfxImpl g = new GfxImpl();
		EpicClient.drawHud(g);
		if (Style.WATERMARK.on() && !Rewind.playing() && !Game.I.hudHidden() && !(mc.screen instanceof ChatScreen)) Watermark.draw(g, 3, g.height() - 3, 0.85f);
		g.end();
	}
}
