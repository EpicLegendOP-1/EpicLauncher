package com.epicstudios.epiclauncher.client.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Block outline colour and width. */
@Mixin(LevelRenderer.class)
public class LevelRendererMixin {
	@ModifyVariable(method = {"renderHitOutline", "submitHitOutline"}, at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private int epic$colour(int colour) {
		return Modules.OUTLINE.enabled() ? Modules.OUTLINE.colour.get() : colour;
	}

	@ModifyVariable(method = {"renderHitOutline", "submitHitOutline"}, at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private float epic$width(float width) {
		return Modules.OUTLINE.enabled() ? Modules.OUTLINE.width.f() : width;
	}
}
