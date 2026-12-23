package com.epicstudios.epiclauncher.client.mixin;

import com.epicstudios.epiclauncher.client.Modules;
import com.epicstudios.epiclauncher.client.rewind.Exporter;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Inject;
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

	/** See Exporter: a video export changes size back and forth for its progress window. */
	@Inject(method = "resize", at = @At("HEAD"), cancellable = true)
	private void epic$keepSize(int width, int height, CallbackInfo ci) {
		if (Exporter.keepsLevelSize()) ci.cancel();
	}
}
