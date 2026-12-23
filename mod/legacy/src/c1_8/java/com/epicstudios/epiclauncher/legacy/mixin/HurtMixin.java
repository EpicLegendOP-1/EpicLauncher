package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Hit Color: the tint of entities that were just hurt. */
@Mixin(LivingEntityRenderer.class)
public class HurtMixin {
	@Unique private static final String PUT = "Ljava/nio/FloatBuffer;put(F)Ljava/nio/FloatBuffer;";

	@Unique private static float epic$part(int shift, float normal) {
		return Modules.HIT_COLOR.enabled() ? (Modules.HIT_COLOR.colour.get() >>> shift & 255) / 255f : normal;
	}

	@ModifyArg(method = "method_10252", at = @At(value = "INVOKE", target = PUT, ordinal = 0, remap = false))
	private float epic$red(float v) { return epic$part(16, v); }

	@ModifyArg(method = "method_10252", at = @At(value = "INVOKE", target = PUT, ordinal = 1, remap = false))
	private float epic$green(float v) { return epic$part(8, v); }

	@ModifyArg(method = "method_10252", at = @At(value = "INVOKE", target = PUT, ordinal = 2, remap = false))
	private float epic$blue(float v) { return epic$part(0, v); }

	@ModifyArg(method = "method_10252", at = @At(value = "INVOKE", target = PUT, ordinal = 3, remap = false))
	private float epic$alpha(float v) { return epic$part(24, v); }
}
