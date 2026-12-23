package com.epicstudios.epiclauncher.client.mixin.upscale;

import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Everything that draws the world asks the game renderer for this picture, so a smaller one can take its place. */
@Mixin(GameRenderer.class)
public interface MainTargetAccessor {
	@Mutable
	@Final
	@Accessor("mainRenderTarget")
	void epic$target(RenderTarget t);
}
