package com.epicstudios.epiclauncher.legacy.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.render.ClientTickTracker;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(MinecraftClient.class)
public interface ClientTickAccessor {
	@Accessor("currentFps") static int epic$fps() { throw new AssertionError(); }

	@Accessor("ticker") ClientTickTracker epic$ticker();

	@Accessor("field_6279") void epic$camera(LivingEntity e);

	@Accessor("fbo") void epic$fbo(Framebuffer f);

	@Invoker("resizeFramebuffer") void epic$resize();
}
