package com.epicstudios.epiclauncher.client.mixin.look;

import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** The post effect that Minecraft shows while you look through a creeper or spider. */
@Mixin(GameRenderer.class)
public interface LookInvoker {
	@Invoker("loadEffect")
	void epic$look(ResourceLocation file);
}
