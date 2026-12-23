package com.epicstudios.epiclauncher.legacy.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.render.ClientTickTracker;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(MinecraftClient.class)
public interface ClientTickAccessor {
	@Accessor("ticker") ClientTickTracker epic$ticker();

	@Accessor("cameraEntity") void epic$camera(Entity e);

	@Accessor("fbo") void epic$fbo(Framebuffer f);

	@Invoker("resizeFramebuffer") void epic$resize();
}
