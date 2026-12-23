package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.legacy.Speed;
import com.mojang.blaze3d.platform.GLX;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The big chunk buffers need the "Use VBOs" way of drawing, whatever the video settings say. */
@Mixin(GLX.class)
public class GlxMixin {
	@Inject(method = "supportsVbo", at = @At("HEAD"), cancellable = true)
	private static void epic$vbo(CallbackInfoReturnable<Boolean> cir) {
		if (Speed.regions) cir.setReturnValue(true);
	}
}
