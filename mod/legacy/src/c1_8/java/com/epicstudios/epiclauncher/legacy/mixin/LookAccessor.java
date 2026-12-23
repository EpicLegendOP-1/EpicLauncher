package com.epicstudios.epiclauncher.legacy.mixin;

import net.minecraft.client.gl.ShaderEffect;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(GameRenderer.class)
public interface LookAccessor {
	@Accessor("shader")
	void epic$effect(ShaderEffect effect);

	@Accessor("shadersEnabled")
	void epic$effectOn(boolean on);
}
