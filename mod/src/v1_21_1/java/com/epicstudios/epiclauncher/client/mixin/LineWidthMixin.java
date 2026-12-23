package com.epicstudios.epiclauncher.client.mixin;

import com.epicstudios.epiclauncher.client.LineWidth;
import com.mojang.blaze3d.systems.RenderSystem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** This Minecraft has one line width for everything, set right before the lines are drawn. */
@Mixin(value = RenderSystem.class, remap = false)
public class LineWidthMixin {
	@ModifyVariable(method = "lineWidth", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private static float epic$width(float width) {
		return LineWidth.now > 0 ? LineWidth.now : width;
	}
}
