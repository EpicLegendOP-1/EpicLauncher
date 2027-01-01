package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.client.EpicClient;
import net.minecraft.client.particle.Particle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A particle only moves on in the 20 steps a second of the game, so its light is looked up once for each step and not for each picture. */
@Mixin(Particle.class)
public class ParticleLightMixin {
	@Unique private int epic$step = -1, epic$light;

	@Inject(method = "method_12243", at = @At("HEAD"), cancellable = true)
	private void epic$again(float part, CallbackInfoReturnable<Integer> cir) {
		if (epic$step == EpicClient.ticks) cir.setReturnValue(epic$light);
	}

	@Inject(method = "method_12243", at = @At("RETURN"))
	private void epic$keep(float part, CallbackInfoReturnable<Integer> cir) {
		epic$light = cir.getReturnValueI();
		epic$step = EpicClient.ticks;
	}
}
