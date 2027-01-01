package com.epicstudios.epiclauncher.client.mixin;

import net.minecraft.client.particle.Particle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The sparks of emotes fly freely: checking every one for blocks in its way is most of what they would cost. */
@Mixin(Particle.class)
public interface ParticleAccessor {
	@Accessor("hasPhysics")
	void epic$physics(boolean on);
}
