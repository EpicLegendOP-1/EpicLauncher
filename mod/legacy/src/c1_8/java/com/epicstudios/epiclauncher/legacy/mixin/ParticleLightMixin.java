package com.epicstudios.epiclauncher.legacy.mixin;

import com.epicstudios.epiclauncher.client.EpicClient;
import net.minecraft.client.particle.Particle;
import net.minecraft.entity.Entity;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** A particle only moves on in the 20 steps a second of the game, so its light is looked up once for each step and not for each picture. */
@Mixin(Particle.class)
public abstract class ParticleLightMixin extends Entity {
	@Unique private int epic$step = -1, epic$light;

	private ParticleLightMixin(World world) { super(world); }

	@Override
	public int getLightmapCoordinates(float part) {
		if (epic$step != EpicClient.ticks) {
			epic$light = super.getLightmapCoordinates(part);
			epic$step = EpicClient.ticks;
		}
		return epic$light;
	}
}
