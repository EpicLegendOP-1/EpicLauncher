package com.epicstudios.epiclauncher.client.mixin.hud;

import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.mods.HudMods;
import com.epicstudios.epiclauncher.client.mods.Sidebar;
import com.epicstudios.epiclauncher.client.rewind.Replay;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.numbers.BlankFormat;
import net.minecraft.network.chat.numbers.NumberFormat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Crosshair, Clean View and Scoreboard mods. */
@Mixin(Hud.class)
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

	@Unique private int epic$fills;

	@Inject(method = "displayScoreboardSidebar", at = @At("HEAD"), cancellable = true)
	private void epic$sidebar(CallbackInfo ci, @Local(argsOnly = true) GuiGraphicsExtractor g) {
		if (Sidebar.hidden()) {
			ci.cancel();
			return;
		}
		g.pose().pushMatrix();
		epic$fills = 0;
		if (!Sidebar.on()) return;
		Sidebar.begin();
		g.pose().translate(Sidebar.x(g.guiWidth()), Sidebar.y(g.guiHeight()));
		g.pose().scale(Sidebar.scale(), Sidebar.scale());
	}

	@Inject(method = "displayScoreboardSidebar", at = @At("RETURN"))
	private void epic$sidebarEnd(CallbackInfo ci, @Local(argsOnly = true) GuiGraphicsExtractor g) {
		if (Sidebar.hidden()) return;
		Sidebar.end(g::fill);
		g.pose().popMatrix();
	}

	/** The title's background comes first. */
	@WrapOperation(method = "displayScoreboardSidebar", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;fill(IIIII)V"))
	private void epic$sidebarFill(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int color, Operation<Void> fill) {
		Sidebar.fill(epic$fills++ == 0, x0, y0, x1, y1, color, (a, b, c, d, e) -> fill.call(g, a, b, c, d, e));
	}

	@ModifyArg(method = "displayScoreboardSidebar", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;text(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)V", ordinal = 0), index = 1)
	private Component epic$sidebarTitle(Component title) {
		return Sidebar.title() ? title : Component.empty();
	}

	@ModifyArg(method = "displayScoreboardSidebar", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;text(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)V"), index = 4)
	private int epic$sidebarText(int color) {
		return Sidebar.text(color);
	}

	@ModifyArg(method = "displayScoreboardSidebar", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;text(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)V"), index = 5)
	private boolean epic$sidebarShadow(boolean shadow) {
		return shadow || Sidebar.shadow();
	}

	@ModifyExpressionValue(method = "displayScoreboardSidebar", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/scores/Objective;numberFormatOrDefault(Lnet/minecraft/network/chat/numbers/NumberFormat;)Lnet/minecraft/network/chat/numbers/NumberFormat;"))
	private NumberFormat epic$numbers(NumberFormat format) {
		return Sidebar.numbers() ? format : BlankFormat.INSTANCE;
	}
}
