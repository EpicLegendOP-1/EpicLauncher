package com.epicstudios.epiclauncher.client.mixin.hud;

import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.mods.HudMods;
import com.epicstudios.epiclauncher.client.mods.Sidebar;
import com.epicstudios.epiclauncher.client.rewind.Replay;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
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
@Mixin(Gui.class)
public class HudLayersMixin {
	@Inject(method = "render", at = @At("HEAD"), cancellable = true)
	private void epic$replayHud(CallbackInfo ci) {
		Replay r = Replay.active();
		if (r != null && r.hidesHud()) ci.cancel();
	}

	@Inject(method = "renderEffects", at = @At("HEAD"), cancellable = true)
	private void epic$effects(CallbackInfo ci) {
		if (HudMods.hidesVanillaEffects()) ci.cancel();
	}

	@Inject(method = "renderCrosshair", at = @At("HEAD"), cancellable = true)
	private void epic$crosshair(CallbackInfo ci) {
		if (Modules.CROSSHAIR.enabled()) ci.cancel();
	}

	@Inject(method = "renderTextureOverlay", at = @At("HEAD"), cancellable = true)
	private void epic$overlay(CallbackInfo ci) {
		if (Modules.CLEAN_VIEW.enabled() && Modules.CLEAN_VIEW.overlays.on()) ci.cancel();
	}

	@Inject(method = "renderVignette", at = @At("HEAD"), cancellable = true)
	private void epic$vignette(CallbackInfo ci) {
		if (Modules.CLEAN_VIEW.enabled() && Modules.CLEAN_VIEW.vignette.on()) ci.cancel();
	}

	@Unique private int epic$fills;

	@Inject(method = "displayScoreboardSidebar", at = @At("HEAD"), cancellable = true)
	private void epic$sidebar(CallbackInfo ci, @Local(argsOnly = true) GuiGraphics g) {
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
	private void epic$sidebarEnd(CallbackInfo ci, @Local(argsOnly = true) GuiGraphics g) {
		if (Sidebar.hidden()) return;
		Sidebar.end(g::fill);
		g.pose().popMatrix();
	}

	/** The title's background comes first. */
	@WrapOperation(method = {"displayScoreboardSidebar", "method_55440"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;fill(IIIII)V"))
	private void epic$sidebarFill(GuiGraphics g, int x0, int y0, int x1, int y1, int color, Operation<Void> fill) {
		Sidebar.fill(epic$fills++ == 0, x0, y0, x1, y1, color, (a, b, c, d, e) -> fill.call(g, a, b, c, d, e));
	}

	// the text method gives back a number until 1.21.5
	@ModifyArg(method = "displayScoreboardSidebar", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)V", ordinal = 0), index = 1, require = 0)
	private Component epic$sidebarTitle(Component title) {
		return Sidebar.title() ? title : Component.empty();
	}

	@ModifyArg(method = "displayScoreboardSidebar", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)V"), index = 4, require = 0)
	private int epic$sidebarText(int color) {
		return Sidebar.text(color);
	}

	@ModifyArg(method = "displayScoreboardSidebar", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)V"), index = 5, require = 0)
	private boolean epic$sidebarShadow(boolean shadow) {
		return shadow || Sidebar.shadow();
	}

	@ModifyArg(method = "method_55440", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)I", ordinal = 0), index = 1, require = 0)
	private Component epic$sidebarTitleOld(Component title) {
		return Sidebar.title() ? title : Component.empty();
	}

	@ModifyArg(method = "method_55440", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)I"), index = 4, require = 0)
	private int epic$sidebarTextOld(int color) {
		return Sidebar.text(color);
	}

	@ModifyArg(method = "method_55440", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)I"), index = 5, require = 0)
	private boolean epic$sidebarShadowOld(boolean shadow) {
		return shadow || Sidebar.shadow();
	}

	@ModifyExpressionValue(method = "displayScoreboardSidebar", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/scores/Objective;numberFormatOrDefault(Lnet/minecraft/network/chat/numbers/NumberFormat;)Lnet/minecraft/network/chat/numbers/NumberFormat;"))
	private NumberFormat epic$numbers(NumberFormat format) {
		return Sidebar.numbers() ? format : BlankFormat.INSTANCE;
	}
}
