package com.epicstudios.epiclauncher.client.mixin.upscale;

import com.epicstudios.epiclauncher.platform.Upscale;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Only the world is drawn smaller. The hand comes after it and the HUD later, so both stay at full resolution. */
@Mixin(GameRenderer.class)
public class UpscaleMixin {
	@ModifyArg(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/ProjectionMatrixBuffer;getBuffer", ordinal = 0), index = 0)
	private Matrix4f epic$projection(Matrix4f projection) {
		return Upscale.project(projection);
	}

	@Inject(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LevelRenderer;render"))
	private void epic$smaller(CallbackInfo ci) {
		Upscale.begin();
	}

	@Inject(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LevelRenderer;render", shift = At.Shift.AFTER))
	private void epic$enlarge(CallbackInfo ci) {
		Upscale.end();
	}
}
