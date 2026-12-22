package com.epicstudios.epiclauncher.client.mixin.fam;

import com.epicstudios.epiclauncher.client.Modules;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Fullbright: raises only the brightness the light map is drawn with, not the saved option. */
@Mixin(LightmapRenderStateExtractor.class)
public class LightMixin {
	@ModifyExpressionValue(method = "extract", at = @At(value = "INVOKE", target = "Ljava/lang/Double;floatValue()F", ordinal = 0))
	private float epic$gamma(float gamma) {
		return Modules.FULLBRIGHT.gamma(gamma);
	}
}
