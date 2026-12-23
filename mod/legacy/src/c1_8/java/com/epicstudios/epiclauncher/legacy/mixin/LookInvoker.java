package com.epicstudios.epiclauncher.legacy.mixin;

import net.minecraft.client.render.GameRenderer;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** The post effect that Minecraft shows while you look through a creeper or spider. */
@Mixin(GameRenderer.class)
public interface LookInvoker {
	@Invoker("loadShader")
	void epic$look(Identifier file);
}
