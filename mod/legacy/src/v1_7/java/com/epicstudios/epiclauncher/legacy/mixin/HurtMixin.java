package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Hit Color: the tint of entities that were just hurt, drawn over the body and then over what it wears. */
@Mixin(LivingEntityRenderer.class)
public class HurtMixin {
	@Unique private static final String RENDER = "render(Lnet/minecraft/entity/LivingEntity;DDDFF)V", COLOR = "Lorg/lwjgl/opengl/GL11;glColor4f(FFFF)V";

	@Unique
	private static void epic$tint(float r, float g, float b, float a) {
		if (Modules.HIT_COLOR.enabled()) {
			int c = Modules.HIT_COLOR.colour.get();
			GL11.glColor4f((c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f, (c >>> 24) / 255f);
		} else GL11.glColor4f(r, g, b, a);
	}

	@Redirect(method = RENDER, at = @At(value = "INVOKE", target = COLOR, ordinal = 3, remap = false))
	private void epic$body(float r, float g, float b, float a) { epic$tint(r, g, b, a); }

	@Redirect(method = RENDER, at = @At(value = "INVOKE", target = COLOR, ordinal = 4, remap = false))
	private void epic$worn(float r, float g, float b, float a) { epic$tint(r, g, b, a); }
}
