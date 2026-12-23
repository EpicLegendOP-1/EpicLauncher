package com.epicstudios.epiclauncher.client.mixin.upscale;

import com.epicstudios.epiclauncher.platform.Upscale;
import org.lwjgl.opengl.GL14C;
import org.lwjgl.opengl.GL33C;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Block textures as sharp as at full resolution, with OpenGL. */
@Mixin(targets = "com.mojang.renderpearl.backend.opengl.GlSampler")
public class GlSamplerMixin {
	@Shadow
	@Final
	private int id;

	@Inject(method = "<init>", at = @At("RETURN"))
	private void epic$sharper(CallbackInfo ci) {
		if (Upscale.textureBias() != 0) GL33C.glSamplerParameterf(id, GL14C.GL_TEXTURE_LOD_BIAS, Upscale.textureBias());
	}
}
