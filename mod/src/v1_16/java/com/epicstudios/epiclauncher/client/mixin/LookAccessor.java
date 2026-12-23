package com.epicstudios.epiclauncher.client.mixin;

import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.PostChain;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(GameRenderer.class)
public interface LookAccessor {
	@Accessor("postEffect") void epic$effect(PostChain effect);

	@Accessor("effectActive") void epic$effectOn(boolean on);
}
