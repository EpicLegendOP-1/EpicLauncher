package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.render.entity.feature.ArmorFeatureRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Enchantment Glint: on worn armor. */
@Mixin(ArmorFeatureRenderer.class)
public class ArmorGlintMixin {
	@Redirect(method = "method_12479", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/platform/GlStateManager;color(FFFF)V", ordinal = 1))
	private static void epic$color(float r, float g, float b, float a) {
		GlStateManager.color(Modules.GLINT.red(r, b), Modules.GLINT.green(g, b), Modules.GLINT.blue(b), a);
	}

	@ModifyConstant(method = "method_12479", constant = @Constant(floatValue = 20))
	private static float epic$speed(float speed) { return Modules.GLINT.speed(speed); }
}
