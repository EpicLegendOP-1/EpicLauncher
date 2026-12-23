package com.epicstudios.epiclauncher.client.mixin.upscale;

import com.epicstudios.epiclauncher.platform.Upscale;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The outlines of glowing players and mobs have their own picture, which stays at full resolution. */
@Mixin(LevelRenderer.class)
public class LevelRendererMixin {
	private static final String ADD = "Lnet/minecraft/client/renderer/PostChain;addToFrame";

	@ModifyArg(method = "render", at = @At(value = "INVOKE", target = ADD, ordinal = 0), index = 1)
	private int epic$outlineWidth(int w) {
		return Upscale.fullWidth(w);
	}

	@ModifyArg(method = "render", at = @At(value = "INVOKE", target = ADD, ordinal = 0), index = 2)
	private int epic$outlineHeight(int h) {
		return Upscale.fullHeight(h);
	}

	/** Only the sampler of the blocks is changed, not the ones menus and items use. */
	@Inject(method = "lambda$addMainPass$0", at = @At(value = "INVOKE", target = "createSampler"))
	private void epic$blockSampler(CallbackInfo ci) {
		Upscale.blockSampler(true);
	}

	@Inject(method = "lambda$addMainPass$0", at = @At(value = "INVOKE", target = "createSampler", shift = At.Shift.AFTER))
	private void epic$otherSamplers(CallbackInfo ci) {
		Upscale.blockSampler(false);
	}
}
