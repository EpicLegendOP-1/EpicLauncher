package com.epicstudios.epiclauncher.client.mixin;

import com.epicstudios.epiclauncher.client.EpicClient;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.particle.Particle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** A particle only moves on in the 20 steps a second of the game, so its light is looked up once for each step and not for each picture. */
@Mixin(Particle.class)
public class ParticleLightMixin {
	@Unique private int epic$step = -1, epic$light;

	@WrapMethod(method = {"getLightColor", "getLightCoords"})
	private int epic$once(float part, Operation<Integer> look) {
		if (epic$step != EpicClient.ticks) {
			epic$light = look.call(part);
			epic$step = EpicClient.ticks;
		}
		return epic$light;
	}
}
