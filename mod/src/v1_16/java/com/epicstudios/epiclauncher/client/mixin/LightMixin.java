package com.epicstudios.epiclauncher.client.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.renderer.LightTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Fullbright: raises only the brightness the light map is drawn with, not the saved option. */
@Mixin(LightTexture.class)
public class LightMixin {
	@ModifyExpressionValue(method = "updateLightTexture", at = @At(value = "FIELD", target = "Lnet/minecraft/client/Options;gamma:D"))
	private double epic$gamma(double gamma) {
		return Modules.FULLBRIGHT.gamma((float) gamma);
	}
}
