package com.epicstudios.epiclauncher.client.mixin.upscale;

import com.epicstudios.epiclauncher.platform.Upscale;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Only the world is drawn smaller. The hand comes after it and the HUD later, so both stay at full resolution. */
@Mixin(GameRenderer.class)
public class UpscaleMixin {
	@Inject(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LevelRenderer;render"))
	private void epic$smaller(CallbackInfo ci) {
		Upscale.begin();
	}

	@Inject(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LevelRenderer;render", shift = At.Shift.AFTER))
	private void epic$enlarge(CallbackInfo ci) {
		Upscale.end();
	}
}
