package com.epicstudios.epiclauncher.client.mixin.fast;

import com.epicstudios.epiclauncher.platform.FastHud;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Overlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** See FastHud. */
@Mixin(Gui.class)
public class GuiMixin {
	@Shadow private Overlay overlay;

	@Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
	private void epic$again(CallbackInfo ci, @Local(argsOnly = true, ordinal = 0) boolean world) {
		if (FastHud.begin(world, overlay)) ci.cancel();
	}
}
