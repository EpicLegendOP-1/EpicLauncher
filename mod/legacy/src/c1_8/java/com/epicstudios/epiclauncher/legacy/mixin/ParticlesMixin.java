package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import net.minecraft.client.particle.ExplosionEmitterParticle;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ParticleManager.class)
public class ParticlesMixin {
	@Inject(method = "addParticle(Lnet/minecraft/client/particle/Particle;)V", at = @At("HEAD"), cancellable = true)
	private void epic$fewer(Particle p, CallbackInfo ci) {
		// an emitter makes the clouds of one explosion, which would not show at all without it
		if (Modules.BOOST.dropParticle() || !(p instanceof ExplosionEmitterParticle) && Modules.BATTLE.dropParticle()) ci.cancel();
	}
}
