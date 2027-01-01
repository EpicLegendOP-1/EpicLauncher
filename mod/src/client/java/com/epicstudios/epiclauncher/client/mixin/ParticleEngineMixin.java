package com.epicstudios.epiclauncher.client.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ParticleEngine.class)
public class ParticleEngineMixin {
	@Inject(method = "createParticle", at = @At("HEAD"), cancellable = true)
	private void epic$fewer(ParticleOptions what, double x, double y, double z, double xd, double yd, double zd, CallbackInfoReturnable<Particle> cir) {
		// these make the clouds of one explosion or mace hit, which would not show at all without them
		boolean start = what.getType() == ParticleTypes.EXPLOSION_EMITTER || what.getType() == ParticleTypes.GUST_EMITTER_LARGE || what.getType() == ParticleTypes.GUST_EMITTER_SMALL;
		if (Modules.BOOST.dropParticle() || !start && Modules.BATTLE.dropParticle()) cir.setReturnValue(null);
	}
}
