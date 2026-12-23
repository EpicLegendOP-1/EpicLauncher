package com.epicstudios.epiclauncher.client.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.renderer.rendertype.TextureTransform;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Enchantment Glint: how fast it moves. */
@Mixin(TextureTransform.class)
public class GlintSpeedMixin {
	@ModifyExpressionValue(method = "setupGlintTexturing", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Util;getMillis()J"))
	private static long epic$speed(long ms) {
		return Modules.GLINT.time(ms);
	}
}
