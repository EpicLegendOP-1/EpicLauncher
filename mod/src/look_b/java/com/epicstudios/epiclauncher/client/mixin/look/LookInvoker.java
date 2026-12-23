package com.epicstudios.epiclauncher.client.mixin.look;

import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** The post effect that Minecraft shows while you look through a creeper or spider. */
@Mixin(GameRenderer.class)
public interface LookInvoker {
	@Accessor("spectatedEntityPostEffect")
	Identifier epic$look();

	@Invoker("setSpectatedEntityPostEffect")
	void epic$look(Identifier id);

	@Invoker("clearSpectatedEntityPostEffect")
	void epic$clear();
}
