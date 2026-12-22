package com.epicstudios.epiclauncher.client.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public class GameRendererMixin {
	@Inject(method = "bobHurt", at = @At("HEAD"), cancellable = true)
	private void epic$hurtCam(CallbackInfo ci) {
		if (Modules.HURT_CAM.enabled()) ci.cancel();
	}
}
