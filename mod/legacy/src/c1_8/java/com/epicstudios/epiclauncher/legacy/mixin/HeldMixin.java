package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.legacy.Shine;
import net.minecraft.client.render.entity.feature.HeldItemRenderer;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** What others hold: see Shine. */
@Mixin(HeldItemRenderer.class)
public class HeldMixin {
	@Inject(method = "render", at = @At("HEAD"))
	private void epic$start(LivingEntity e, float a, float b, float c, float d, float f, float g, float h, CallbackInfo ci) { Shine.far = Shine.far(e); }

	@Inject(method = "render", at = @At("RETURN"))
	private void epic$end(LivingEntity e, float a, float b, float c, float d, float f, float g, float h, CallbackInfo ci) { Shine.far = false; }
}
