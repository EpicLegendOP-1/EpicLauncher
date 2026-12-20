package com.epicstudios.epiclauncher.lite.mc.mixin;

import com.epicstudios.epiclauncher.lite.Badge;
import com.epicstudios.epiclauncher.lite.mc.DrawImpl;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.ChatScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
public class HudMixin {
	@Inject(method = "render", at = @At("TAIL"))
	private void epic$watermark(GuiGraphics pose, net.minecraft.client.DeltaTracker delta, CallbackInfo ci) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.options.hideGui || mc.screen instanceof ChatScreen) return;
		Badge.hud(new DrawImpl(pose));
	}
}
