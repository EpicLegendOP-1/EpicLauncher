package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Enchantment Glint: on worn armor. */
@Mixin(LivingEntityRenderer.class)
public class ArmorGlintMixin {
	@Redirect(method = "render(Lnet/minecraft/entity/LivingEntity;DDDFF)V", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL11;glColor4f(FFFF)V", ordinal = 1, remap = false))
	private void epic$color(float r, float g, float b, float a) {
		GL11.glColor4f(Modules.GLINT.red(r, b), Modules.GLINT.green(g, b), Modules.GLINT.blue(b), a);
	}

	@ModifyConstant(method = "render(Lnet/minecraft/entity/LivingEntity;DDDFF)V", constant = @Constant(floatValue = 20))
	private float epic$speed(float speed) { return Modules.GLINT.speed(speed); }
}
